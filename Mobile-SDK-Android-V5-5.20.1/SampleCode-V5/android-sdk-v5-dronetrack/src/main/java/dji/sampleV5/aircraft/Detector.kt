package dji.sampleV5.aircraft

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import dji.sdk.keyvalue.value.common.RectF
import org.pytorch.executorch.EValue
import org.pytorch.executorch.EValue.Companion.from
import org.pytorch.executorch.Module
import org.pytorch.executorch.Tensor.Companion.allocateFloatBuffer
import org.pytorch.executorch.Tensor.Companion.fromBlob
import java.io.File
import java.io.IOException
import java.nio.FloatBuffer
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import androidx.core.graphics.scale
import android.os.SystemClock

class Detector {

    private val TAG = "Detector"
    private val MODEL_SSD_NAME_VULKAN = "ssdlite320_mobilenet_v3_vulkan.pte"
    private val MODEL_SSD_NAME_XNNPACK = "ssdlite320_mobilenet_v3_xnnpack.pte"
    private val MODEL_REID_NAME_VULKAN = "reid_resnet50_vulkan.pte"
    private val MODEL_REID_NAME_XNNPACK = "reid_resnet50_xnnpack.pte"
    private val SSD_INPUT_SIZE = 320 // SSDLite resolution 320x320
    private val REID_HEIGHT = 256
    private val REID_WIDTH = 128
    private var confidenceThreshold = 0.30f
    private var iouThreshold = 0.25f

    private var isSsdLoaded: Boolean = false
    private var isReidLoaded: Boolean = false
    private var ssdModule: Module? = null
    private var reidModule: Module? = null
    
    private var targetFeature: FloatArray? = null

    fun resetTarget() {
        targetFeature = null
    }

    fun setConfidenceThreshold(threshold: Float) {
        this.confidenceThreshold = threshold
    }

    fun setIouThreshold(threshold: Float) {
        this.iouThreshold = threshold
    }

    class NmsBox(
        val rect: RectF,
        val score: Float,
        val classId: Int,
        val label: String
    )

    data class TargetBox(
        val rect: RectF,
        val label: String,
        val score: Float
    )

    @Throws(IOException::class)
    fun assetFilePath(context: Context, assetName: String): String {
        val file = File(context.filesDir, assetName)
        if (!file.exists() || file.length() == 0L) {
            context.assets.open(assetName).use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
        return file.absolutePath
    }

    @Synchronized
    fun loadModel(context: Context, modelType: String): Boolean {
        // No switch-case in Kotlin :(
        if (modelType == "ssd") {
            if (isSsdModelLoaded()) return true
            return try {
                val modelPath = assetFilePath(context, MODEL_SSD_NAME_VULKAN)
                Log.d(TAG, "Loading SSD model from: $modelPath")
                ssdModule = Module.load(modelPath)
                isSsdLoaded = true
                Log.i(TAG, "Loaded SSD module successfully!")
                true
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to load SSD model", t)
                isSsdLoaded = false
                ssdModule = null
                false
            }
        } else if (modelType == "reid") {
            if (isReidModelLoaded()) return true
            return try {
                val modelPath = assetFilePath(context, MODEL_REID_NAME_VULKAN)
                Log.d(TAG, "Loading ReID model from: $modelPath")
                reidModule = Module.load(modelPath)
                isReidLoaded = true
                Log.i(TAG, "Loaded ReID module successfully!")
                true
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to load ReID model", t)
                isReidLoaded = false
                reidModule = null
                false
            }
        } else {
            Log.e(TAG, "Attempt at loading unknown model")
            return false
        }
    }

    class Recognition(val classIndex: Int, val title: String, val confidence: Float) :
        Comparable<Recognition> {
        override fun compareTo(other: Recognition): Int {
            return other.confidence.compareTo(this.confidence)
        }

        override fun toString(): String {
            return String.format(
                Locale.US, "%s (#%d): %.1f%%", title, classIndex, confidence * 100.0f
            )
        }
    }

    class DetectionResult {
        val targets: List<TargetBox>
        val topRecognitions: List<Recognition>
        val inferenceSsdTimeMs: Long
        val inferenceReidTimeMs: Long
        val success: Boolean
        val errorMessage: String?

        constructor(
            targets: List<TargetBox>?, topRecognitions: List<Recognition>?, inferenceSsdTimeMs: Long, inferenceReidTimeMs: Long
        ) {
            this.targets = targets ?: emptyList()
            this.topRecognitions = topRecognitions ?: emptyList()
            this.inferenceSsdTimeMs = inferenceSsdTimeMs
            this.inferenceReidTimeMs = inferenceReidTimeMs
            this.success = true
            this.errorMessage = null
        }

        constructor(errorMessage: String?) {
            this.targets = emptyList()
            this.topRecognitions = emptyList()
            this.inferenceSsdTimeMs = 0
            this.inferenceReidTimeMs = 0
            this.success = false
            this.errorMessage = errorMessage
        }

        val topRecognition: Recognition?
            get() = topRecognitions.firstOrNull()
    }

    fun isSsdModelLoaded(): Boolean {
        return isSsdLoaded && ssdModule != null
    }

    fun isReidModelLoaded(): Boolean {
        return isReidLoaded && reidModule != null
    }

    fun detect(bitmap: Bitmap?): DetectionResult {
        if (!isSsdModelLoaded() || !isReidModelLoaded() || bitmap == null) {
            return DetectionResult("Model is not loaded or frame is null")
        }

        var scaledBitmap: Bitmap? = null
        try {
            scaledBitmap = bitmap.scale(SSD_INPUT_SIZE, SSD_INPUT_SIZE)

//            Three color channels
            val inTensorBuffer = allocateFloatBuffer(3 * SSD_INPUT_SIZE * SSD_INPUT_SIZE)
            bitmapToFloatBuffer(scaledBitmap, inTensorBuffer)

            val inputTensor = fromBlob(
                inTensorBuffer, longArrayOf(1, 3, SSD_INPUT_SIZE.toLong(), SSD_INPUT_SIZE.toLong())
            )

            var startTime = SystemClock.uptimeMillis()

            val ssdOutputs: Array<EValue> = ssdModule?.forward(from(inputTensor))
                ?: return DetectionResult("SSD: Forward pass returned null output")
            // val reidOutput: Array<EValue> = reidModule?.forward(from(inputTensor))
            //     ?: return DetectionResult("ReID: Forward pass returned null output")
            val elapsedSsdTime = SystemClock.uptimeMillis() - startTime

            val targetBoxes = mutableListOf<TargetBox>()
            val topRecognitions = mutableListOf<Recognition>()
            val rawBoxes = mutableListOf<NmsBox>()

            if (ssdOutputs.size >= 2) {
                val boxesData = ssdOutputs[0].toTensor().dataAsFloatArray
                val scoresData = ssdOutputs[1].toTensor().dataAsFloatArray

                val numBoxes = boxesData.size / 4
                val numClasses = if (numBoxes > 0) scoresData.size / numBoxes else 0

                for (i in 0 until numBoxes) {
                    var maxScore = -1.0f
                    var maxClassId = -1

                    for (c in 1 until numClasses) {
                        val score = scoresData[i * numClasses + c]
                        if (score > maxScore) {
                            maxScore = score
                            maxClassId = c
                        }
                    }

                    if (maxScore >= confidenceThreshold && maxClassId == 1) {
                        val x1 = (boxesData[i * 4] / SSD_INPUT_SIZE).toDouble().coerceIn(0.0, 1.0)
                        val y1 = (boxesData[i * 4 + 1] / SSD_INPUT_SIZE).toDouble().coerceIn(0.0, 1.0)
                        val x2 = (boxesData[i * 4 + 2] / SSD_INPUT_SIZE).toDouble().coerceIn(0.0, 1.0)
                        val y2 = (boxesData[i * 4 + 3] / SSD_INPUT_SIZE).toDouble().coerceIn(0.0, 1.0)

                        val rect = RectF(
                            min(x1, x2), min(y1, y2), max(x1, x2), max(y1, y2)
                        )
                        rawBoxes.add(NmsBox(rect, maxScore, maxClassId, "Target"))
                    }
                }
            }

            var elapsedReidTime = 0L

            if (rawBoxes.isNotEmpty()) {
                val nmsFiltered = applyNMS(rawBoxes, iouThreshold)
                val validBoxes = mutableListOf<TargetBox>()
                
                for (box in nmsFiltered) {
                    val rect = box.rect
                    val left = rect.left ?: 0.0
                    val right = rect.right ?: 0.0
                    val top = rect.top ?: 0.0
                    val bottom = rect.bottom ?: 0.0

                    val boxArea = (right - left) * (bottom - top)
                    if (boxArea in 0.001..0.95) {
                        validBoxes.add(TargetBox(box.rect, box.label, box.score))
                        topRecognitions.add(Recognition(box.classId, box.label, box.score))
                    }
                }

                startTime = SystemClock.uptimeMillis()
                if (validBoxes.isNotEmpty()) {
                    if (targetFeature == null) {
                        val firstBox = validBoxes.first()
                        targetFeature = getReidFeature(bitmap, firstBox.rect)
                        targetBoxes.add(firstBox)
                    } else {
                        var bestBox: TargetBox? = null
                        var bestSim = -1.0f
                        
                        for (box in validBoxes) {
                            val feature = getReidFeature(bitmap, box.rect)
                            if (feature != null) {
                                val sim = cosineSimilarity(targetFeature!!, feature)
                                if (sim > bestSim) {
                                    bestSim = sim
                                    bestBox = box
                                }
                            }
                        }
                        
                        if (bestBox != null) {
                            targetBoxes.add(bestBox)
                        } else {
                            targetBoxes.add(validBoxes.first())
                        }
                    }
                }
                elapsedReidTime = SystemClock.uptimeMillis() - startTime
            }
            // Fallback for placeholder models
            if (targetBoxes.isEmpty() && topRecognitions.isNotEmpty()) {
                val top = topRecognitions[0]
                val fallbackRect = RectF(0.25, 0.20, 0.75, 0.80)
                targetBoxes.add(
                    TargetBox(
                        fallbackRect, "Target", max(0.25f, top.confidence)
                    )
                )
            }

//            Should be 1 as long as cap is enabled
            Log.d(
                TAG, "Detection completed in $elapsedSsdTime ms, targets found: ${targetBoxes.size}"
            )
            return DetectionResult(targetBoxes, topRecognitions, elapsedSsdTime, elapsedReidTime)
        } catch (t: Throwable) {
            Log.e(TAG, "Error during detection: ${t.message}", t)
            return DetectionResult("Inference error: ${t.message}")
        } finally {
            if (scaledBitmap != null && scaledBitmap != bitmap) {
                scaledBitmap.recycle()
            }
        }
    }

    private fun bitmapToFloatBuffer(bitmap: Bitmap, buffer: FloatBuffer) {
        val width = bitmap.width
        val height = bitmap.height
        val area = width * height
        val pixels = IntArray(area)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        for (i in 0 until area) {
            val pixel = pixels[i]
            val r = ((pixel shr 16) and 0xFF) / 255.0f
            val g = ((pixel shr 8) and 0xFF) / 255.0f
            val b = (pixel and 0xFF) / 255.0f

            // CHW layout: R -> G -> B
            buffer.put(i, r)
            buffer.put(area + i, g)
            buffer.put(2 * area + i, b)
        }
    }

    private fun applyNMS(boxes: MutableList<NmsBox>, iouThreshold: Float): MutableList<NmsBox> {
        boxes.sortByDescending { it.score }

        val selected = mutableListOf<NmsBox>()
        for (box in boxes) {
            var keep = true
            for (selectedBox in selected) {
                if (calculateIoU(box.rect, selectedBox.rect) > iouThreshold) {
                    keep = false
                    break
                }
            }
            if (keep) {
                selected.add(box)
            }
        }
        return selected
    }

    private fun getReidFeature(bitmap: Bitmap, rect: RectF): FloatArray? {
        val width = bitmap.width
        val height = bitmap.height

        val left = (max(0.0, rect.left ?: 0.0) * width).toInt()
        val top = (max(0.0, rect.top ?: 0.0) * height).toInt()
        val right = (min(1.0, rect.right ?: 1.0) * width).toInt()
        val bottom = (min(1.0, rect.bottom ?: 1.0) * height).toInt()

        if (right <= left || bottom <= top) return null

        val crop = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
        val scaledCrop = crop.scale(REID_WIDTH, REID_HEIGHT, true)

        val inTensorBuffer = allocateFloatBuffer(3 * REID_WIDTH * REID_HEIGHT)
        bitmapToFloatBuffer(scaledCrop, inTensorBuffer)

        if (crop != bitmap) crop.recycle()
        if (scaledCrop != bitmap && scaledCrop != crop) scaledCrop.recycle()

        val inputTensor = fromBlob(
            inTensorBuffer, longArrayOf(1, 3, REID_HEIGHT.toLong(), REID_WIDTH.toLong())
        )

        val reidOutputs = reidModule?.forward(from(inputTensor))
        return if (reidOutputs != null && reidOutputs.isNotEmpty() && reidOutputs[0].isTensor) {
            reidOutputs[0].toTensor().dataAsFloatArray
        } else null
    }

    private fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        var dot = 0.0f
        var normA = 0.0f
        var normB = 0.0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        return (dot / (Math.sqrt(normA.toDouble()) * Math.sqrt(normB.toDouble()))).toFloat()
    }
}
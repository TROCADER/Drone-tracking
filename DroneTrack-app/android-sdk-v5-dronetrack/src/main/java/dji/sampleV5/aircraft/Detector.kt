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
import kotlin.math.max
import kotlin.math.min
import androidx.core.graphics.scale
import android.os.SystemClock

class Detector {

    enum class ModelTypes {
        SSD, REID
    }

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

    fun setConfidenceThreshold(threshold: Float) {
        this.confidenceThreshold = threshold
    }

    fun setIouThreshold(threshold: Float) {
        this.iouThreshold = threshold
    }

    class RawTargetBox(
        val rect: RectF,
        val label: String,
        val score: Float,
    )

    data class TargetBox(
        val rect: RectF,
        val label: String,
        val score: Float,
        val featureVector: FloatArray?,
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as TargetBox

            if (score != other.score) return false
            if (rect != other.rect) return false
            if (label != other.label) return false
            if (!featureVector.contentEquals(other.featureVector)) return false

            return true
        }

        override fun hashCode(): Int {
            var result = score.hashCode()
            result = 31 * result + rect.hashCode()
            result = 31 * result + label.hashCode()
            result = 31 * result + (featureVector?.contentHashCode() ?: 0)
            return result
        }
    }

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
    fun loadModel(context: Context, modelType: ModelTypes): Boolean {
        // No switch-case in Kotlin :(
        if (modelType == ModelTypes.SSD) {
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
        } else if (modelType == ModelTypes.REID) {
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


    class DetectionResult {
        val targets: List<TargetBox>
        val inferenceSsdTimeMs: Long
        val inferenceReidTimeMs: Long
        val success: Boolean
        val errorMessage: String?

        constructor(
            targets: List<TargetBox>?, inferenceSsdTimeMs: Long, inferenceReidTimeMs: Long
        ) {
            this.targets = targets ?: emptyList()
            this.inferenceSsdTimeMs = inferenceSsdTimeMs
            this.inferenceReidTimeMs = inferenceReidTimeMs
            this.success = true
            this.errorMessage = null
        }

        constructor(errorMessage: String?) {
            this.targets = emptyList()
            this.inferenceSsdTimeMs = 0
            this.inferenceReidTimeMs = 0
            this.success = false
            this.errorMessage = errorMessage
        }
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

            val startTime = SystemClock.uptimeMillis()
            val ssdOutputs: Array<EValue> = runObjectDetection(scaledBitmap)
                ?: return DetectionResult("SSD: Forward pass returned null output")

            val elapsedSsdTime = SystemClock.uptimeMillis() - startTime

            val rawTargetBoxes = filterDetections(ssdOutputs)

            val reidStartTime = SystemClock.uptimeMillis()
            val targetBoxes = attachFeatureVectors(bitmap, rawTargetBoxes)
            val elapsedReidTime = SystemClock.uptimeMillis() - reidStartTime

//            Should be 1 as long as cap is enabled
            Log.d(
                TAG,
                "Detection completed in $elapsedSsdTime ms (ReID: $elapsedReidTime ms), targets found: ${targetBoxes.size}"
            )
            return DetectionResult(targetBoxes, elapsedSsdTime, elapsedReidTime)
        } catch (t: Throwable) {
            Log.e(TAG, "Error during detection: ${t.message}", t)
            return DetectionResult("Inference error: ${t.message}")
        } finally {
            if (scaledBitmap != null && scaledBitmap != bitmap) {
                scaledBitmap.recycle()
            }
        }
    }

    private fun attachFeatureVectors(
        bitmap: Bitmap,
        rawTargetBoxes: MutableList<RawTargetBox>
    ): List<TargetBox> {
        return rawTargetBoxes.map {
            TargetBox(it.rect, it.label, it.score, featureVector = extractFeature(bitmap, it.rect))
        }
    }

    private fun filterDetections(ssdOutputs: Array<EValue>): MutableList<RawTargetBox> {

        val rawBoxes = extractHighConfidenceBoxes(ssdOutputs)

        val nmsFiltered = applyNMS(rawBoxes, iouThreshold)
        val targetBoxes = mutableListOf<RawTargetBox>()

        for (box in nmsFiltered) {
            val rect = box.rect
            val left = rect.left ?: 0.0
            val right = rect.right ?: 0.0
            val top = rect.top ?: 0.0
            val bottom = rect.bottom ?: 0.0

            val boxArea = (right - left) * (bottom - top)
            if (boxArea in 0.001..0.95) {
                targetBoxes.add(RawTargetBox(box.rect, box.label, box.score))
            }
        }


        return targetBoxes
    }

    private fun runObjectDetection(scaledBitmap: Bitmap): Array<EValue>? {
        //            Three color channels
        val inTensorBuffer = allocateFloatBuffer(3 * SSD_INPUT_SIZE * SSD_INPUT_SIZE)
        bitmapToFloatBuffer(scaledBitmap, inTensorBuffer)

        val inputTensor = fromBlob(
            inTensorBuffer, longArrayOf(1, 3, SSD_INPUT_SIZE.toLong(), SSD_INPUT_SIZE.toLong())
        )


        val ssdOutputs1: Array<EValue>? = ssdModule?.forward(from(inputTensor))
        return ssdOutputs1
    }

    private fun extractHighConfidenceBoxes(ssdOutputs: Array<EValue>): MutableList<RawTargetBox> {
        val rawBoxes = mutableListOf<RawTargetBox>()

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
                    rawBoxes.add(RawTargetBox(rect, "Target", maxScore))
                }
            }
        }
        return rawBoxes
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

    private fun applyNMS(
        boxes: MutableList<RawTargetBox>,
        iouThreshold: Float
    ): MutableList<RawTargetBox> {
        boxes.sortByDescending { it.score }

        val selected = mutableListOf<RawTargetBox>()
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

    fun extractFeatures(bitmap: Bitmap, rects: List<RectF>): List<FloatArray> {
        val features = mutableListOf<FloatArray>()
        for (rect in rects) {
            val feature = extractFeature(bitmap, rect)
            if (feature != null) {
                features.add(feature)
            }
        }
        return features
    }

    fun extractFeature(bitmap: Bitmap, rect: RectF): FloatArray? {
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
}
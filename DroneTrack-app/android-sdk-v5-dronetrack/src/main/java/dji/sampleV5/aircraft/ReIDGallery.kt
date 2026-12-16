package dji.sampleV5.aircraft

import android.util.Log
import dji.sampleV5.aircraft.Detector.TargetBox
import org.ojalgo.optimisation.ExpressionsBasedModel
import org.ojalgo.optimisation.Variable

class ReIDGallery {
    class Subject(val featureVec: TargetFeature, val detectionTime: Long) {
        fun assignDetection(
            detectionFeatureVec: TargetFeature,
            mixinFactor: Float,
            detectionTime: Long
        ) {
            if (featureVec.size != detectionFeatureVec.size) {
                Log.e(
                    "Subject",
                    "assignDetection: missmatched lengths current:${featureVec.size} and detection ${detectionFeatureVec.size}"
                )
            }

            for ([i, element] in detectionFeatureVec.withIndex()) {
                featureVec[i] = (1 - mixinFactor) * featureVec[i] + mixinFactor * element;
            }
        }
    }

    constructor(mixinFactor: Float) {
        this.mixinFactor = mixinFactor
    }
    
    private val TAG = "ReID Gallery"
    private val MAX_GALLERY_SIZE = 10 // TODO: Tweak
    private var gallerySize = 0


    var targetFeatureGallery: Array<Subject?> = arrayOfNulls(MAX_GALLERY_SIZE)
    private var mixinFactor = 0.05f

    private var trackingSubjectIndex : Int? = null
    fun setTrackingSubject(index: Int){
        trackingSubjectIndex = index
    }
    fun assignDetections(
        detections: List<TargetBox>,
    ): Pair<TargetBox, TargetFeature>? {
        //TODO: We should probobly error here. This should
        //      never be called with uninitalized Kalman filter
        if (isEmpty()) {
            return null;
        }

        //Based on https://www.ojalgo.org/optimisation-cookbook/#assignment
        val minSimilarity = 0.5
        val model = ExpressionsBasedModel()
        val objective = model.getObjective()
        val assign =
            Array(detections.size) { arrayOfNulls<Variable>(targetFeatureGallery.size) }

        for ([detectionIndex, detection] in detections.withIndex()) {
            val detectedFeature = detection.featureVector ?: continue
            for ([galleryIndex, targetFeature] in targetFeatureGallery.withIndex()) {
                val galleryFeature = targetFeature?.featureVec ?: continue
                val similarity = cosineSimilarity(detectedFeature, galleryFeature)
                if (similarity.isNaN() || similarity < minSimilarity) continue

                val v = model.newBinaryVariable("x_${detectionIndex}_${galleryIndex}")
                objective.set(v, -similarity)
                assign[detectionIndex][galleryIndex] = v
            }
        }

        for (detectionIndex in detections.indices) {
            val rowVars = assign[detectionIndex].filterNotNull()
            if (rowVars.isEmpty()) continue
            //each detection should be assigned to at most one gallery immage
            val constraint = model.newConstraint("detection_$detectionIndex").upper(1)
            for (it in rowVars) {
                constraint.set(it, 1)
            }
        }

        for (galleryIndex in targetFeatureGallery.indices) {
            val colVars = detections.indices.mapNotNull { assign[it][galleryIndex] }
            if (colVars.isEmpty()) continue

            // We want at most one detection per gallery image
            val constraint = model.newConstraint("gallery_$galleryIndex").upper(1)
            for (it in colVars) {
                constraint.set(it, 1)
            }
        }

        if (!assign.any { row -> row.any { it != null } }) {
            return null
        }

        val result = model.minimise()
        if (!result.isOptimal) {
            Log.e(TAG, "selectTargetBox: Assignment failed with state: ${result.state}")
            return null
        }

        val pairedDetections = mutableSetOf<Int>()

        var targetFeature: Pair<TargetBox,FloatArray>? = null
        for ([detectionIndex, detection] in detections.withIndex()) {
            for ([galleryIndex, subject] in targetFeatureGallery.withIndex()) {
                val v = assign[detectionIndex][galleryIndex] ?: continue
                if (v.booleanValue()) {
                    // Null assert here is fine since if it was null we would have not created a
                    // variable corresponding to it
                    subject?.assignDetection(
                        detection.featureVector!!,
                        mixinFactor, System.currentTimeMillis()
                    )

                    if (galleryIndex == trackingSubjectIndex) {
                        targetFeature = Pair(detection, subject!!.featureVec)
                    }
                    pairedDetections.add(detectionIndex)
                }
            }
        }

        val unpairedDetections = detections.filterIndexed { index, detection ->
            index !in pairedDetections && detection.featureVector != null
        }

        //TODO: Figure out how to sort the gallery to add the most likely people last
        for (detection in unpairedDetections){
            addNewPersonToGallery(detection.featureVector!!,System.currentTimeMillis())
        }

        return targetFeature
    }

    fun addNewPersonToGallery(targetFeature: TargetFeature, detectionTime: Long): Int? {
        if (targetFeature.isEmpty()) return null

        Log.i(TAG, "Current gallery size: $gallerySize")
        if (gallerySize < MAX_GALLERY_SIZE) {
            val subjectToInsert = Subject(featureVec = targetFeature, detectionTime = detectionTime)
            val insertionIndex = gallerySize
            targetFeatureGallery[insertionIndex] = subjectToInsert
            gallerySize++
            return insertionIndex
        }

        // no more space  so gallery is non-empty. We replace the oldest subject (lowest timestamp)
        val oldestIndex = targetFeatureGallery
            .withIndex()
            .filter { it.value != null && it.index != trackingSubjectIndex}
            .minByOrNull { it.value!!.detectionTime }
            ?.index!!

        val subjectToInsert = Subject(featureVec = targetFeature, detectionTime = detectionTime)
        targetFeatureGallery[oldestIndex] = subjectToInsert
        Log.i(TAG, "Full, replaced oldest at index $oldestIndex")


        return null
    }

    fun isEmpty(): Boolean {
        return gallerySize <= 0
    }

    fun resetGallery() {
        targetFeatureGallery = arrayOfNulls(MAX_GALLERY_SIZE)
        gallerySize = 0
    }
}
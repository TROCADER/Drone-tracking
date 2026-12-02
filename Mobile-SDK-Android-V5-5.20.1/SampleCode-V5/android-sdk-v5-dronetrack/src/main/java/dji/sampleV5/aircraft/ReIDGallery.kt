package dji.sampleV5.aircraft

import android.util.Log

class ReIDGallery {
    class Subject(val featureVec: TargetFeature, val age: Long) {}
    private val TAG = "ReID Gallery"
    private val MAX_GALLERY_SIZE = 100
    private var gallerySize = 0

    var targetFeatureGallery: Array<Subject?> = arrayOfNulls(MAX_GALLERY_SIZE)

    fun addToGallery(targetFeature: TargetFeature?, targetAge: Long): Boolean {
        Log.i(TAG, "Start add")
        if (targetFeature == null || targetFeature.isEmpty()) return false
        Log.i(TAG, "After check")
        val similarityThreshold = 0.85f

        for (i in 0 until gallerySize) {
            Log.i(TAG, "Current: $i")
            val currentSubject = targetFeatureGallery[i] ?: continue
            Log.i(TAG, "$i: Feature vector ${currentSubject.featureVec.contentToString()}")
            val sim = cosineSimilarity(currentSubject.featureVec, targetFeature)
            
            if (sim > similarityThreshold) {
                Log.i(TAG, "Target similar, not added")
                return true
            }
        }

        Log.i(TAG, "Current gallery size: $gallerySize")
        if (gallerySize < MAX_GALLERY_SIZE) {
            val subjectToInsert = Subject(featureVec = targetFeature, age = targetAge)
            targetFeatureGallery[gallerySize] = subjectToInsert
            gallerySize++
            Log.i(TAG,"Not full")
        } else {
            Log.i(TAG, "Gallery full")
            var oldestIndex = 0
            var oldestAge = Long.MAX_VALUE
            for (i in 0 until MAX_GALLERY_SIZE) {
                val age = targetFeatureGallery[i]?.age ?: continue
                if (age < oldestAge) {
                    oldestAge = age
                    oldestIndex = i
                }
            }
            
            val subjectToInsert = Subject(featureVec = targetFeature, age = targetAge)
            targetFeatureGallery[oldestIndex] = subjectToInsert
            Log.i(TAG, "Full, replaced oldest at index $oldestIndex")
        }
        
        return true
    }

    fun isEmpty(): Boolean {
        return gallerySize <= 0
    }

    fun resetGallery() {
        targetFeatureGallery = arrayOfNulls(MAX_GALLERY_SIZE)
        gallerySize = 0
    }
}
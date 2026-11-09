package com.example.faceguard.face

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy

/**
 * Converts an [ImageProxy] to an upright [Bitmap], correcting for camera rotation.
 * Called on the analyser thread before passing to FaceEngine.
 */
fun ImageProxy.toUprightBitmap(): Bitmap {
    val bmp = toBitmap()
    val rot = imageInfo.rotationDegrees
    if (rot == 0) return bmp
    val m = Matrix().apply { postRotate(rot.toFloat()) }
    return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
}

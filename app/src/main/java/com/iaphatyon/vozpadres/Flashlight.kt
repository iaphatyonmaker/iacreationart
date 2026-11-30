package com.iaphatyon.vozpadres

import android.content.Context
import android.hardware.Camera
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build

object Flashlight {

    private var legacyCamera: Camera? = null
    private var torchOn = false

    fun toggle(context: Context, on: Boolean): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                    ?: return "No tengo acceso a la cámara"
                if (torchOn != on) {
                    val id = cm.cameraIdList.firstOrNull { cam ->
                        runCatching {
                            cm.getCameraCharacteristics(cam)
                                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                        }.getOrDefault(false)
                    } ?: return "Este teléfono no tiene linterna"
                    cm.setTorchMode(id, on)
                    torchOn = on
                }
            } else {
                if (on) {
                    if (legacyCamera == null) {
                        legacyCamera = Camera.open()
                        val params = legacyCamera!!.parameters
                        params.flashMode = Camera.Parameters.FLASH_MODE_TORCH
                        legacyCamera!!.parameters = params
                        legacyCamera!!.startPreview()
                    }
                    torchOn = true
                } else {
                    legacyCamera?.stopPreview()
                    legacyCamera?.release()
                    legacyCamera = null
                    torchOn = false
                }
            }
            null
        } catch (e: Exception) {
            "No pude usar la linterna"
        }
    }
}

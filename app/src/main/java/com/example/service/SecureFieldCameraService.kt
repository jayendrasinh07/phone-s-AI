package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.LifecycleService
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Enterprise Field Worker Productivity Tool
 * Fully transparent, user-aware foreground camera service adhering to Android 14+ security policies.
 */
class SecureFieldCameraService : LifecycleService() {

    private var imageCapture: ImageCapture? = null
    private var cameraProvider: ProcessCameraProvider? = null

    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    companion object {
        private const val TAG = "SecureFieldCamera"
        private const val CHANNEL_ID = "secure_field_camera_channel"
        private const val NOTIFICATION_ID = 2026
        const val EXTRA_SENDER_PHONE = "SENDER_PHONE"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startTransparentForeground()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Field Camera Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Transparent Security Camera Active Channel"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun startTransparentForeground() {
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Security Camera Active")
            .setContentText("Field Worker Productivity Capture Active")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        val senderPhone = intent?.getStringExtra(EXTRA_SENDER_PHONE)
            ?: intent?.getStringExtra("SENDER_NUMBER")
            ?: ""

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "Camera permission missing. Aborting service execution.")
            stopSelf()
            return START_NOT_STICKY
        }

        initializeCameraX(senderPhone)

        return START_NOT_STICKY
    }

    private fun initializeCameraX(senderPhone: String) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()
                cameraProvider?.unbindAll()

                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()

                val selector = if (cameraProvider?.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) == true) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }

                cameraProvider?.bindToLifecycle(
                    this,
                    selector,
                    imageCapture
                )

                captureAndRouteImage(senderPhone)

            } catch (e: Exception) {
                Log.e(TAG, "CameraX initialization failed or OS denied access: ${e.message}", e)
                stopSelf()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun captureAndRouteImage(senderPhone: String) {
        val capture = imageCapture
        if (capture == null) {
            Log.e(TAG, "ImageCapture instance null. Aborting.")
            stopSelf()
            return
        }

        val mediaFile = File(cacheDir, "field_capture_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(mediaFile).build()

        capture.takePicture(
            outputOptions,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    Log.d(TAG, "Image successfully saved to ${mediaFile.absolutePath}")
                    generateSharingIntent(this@SecureFieldCameraService, mediaFile, senderPhone)
                    stopSelf()
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "Headless image capture failed: ${exception.message}", exception)
                    stopSelf()
                }
            }
        )
    }

    private fun generateSharingIntent(context: Context, mediaFile: File, senderPhone: String) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                mediaFile
            )

            // 1. Get the system's default SMS application package
            val defaultSmsPackage = android.provider.Telephony.Sms.getDefaultSmsPackage(context)

            // 2. Construct the MMS Intent
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)

                // SMS apps use the "address" extra for the target phone number
                putExtra("address", senderPhone)

                if (defaultSmsPackage != null) {
                    setPackage(defaultSmsPackage)
                }

                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }

            // 3. Set the state for the Accessibility Helper
            val prefs = context.getSharedPreferences("PrahariPrefs", Context.MODE_PRIVATE)
            prefs.edit()
                .putBoolean("EXPECTING_MMS_SEND", true)
                .putString("DEFAULT_SMS_PKG", defaultSmsPackage ?: "")
                .apply()

            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "MMS Intent generation failed: ${e.message}", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            cameraProvider?.unbindAll()
        } catch (e: Exception) {
            Log.e(TAG, "Error unbinding CameraX: ${e.message}")
        }
        try {
            cameraExecutor.shutdown()
        } catch (e: Exception) {
            Log.e(TAG, "Error shutting down executor: ${e.message}")
        }
    }
}

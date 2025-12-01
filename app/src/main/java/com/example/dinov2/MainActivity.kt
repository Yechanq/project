package com.example.dinov2

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var anomalyDetector: AnomalyDetector

    private lateinit var imageView: ImageView
    private lateinit var btnPickImage: Button
    private lateinit var btnDetect: Button
    private lateinit var txtResult: TextView

    // 현재 선택된 이미지 비트맵
    private var selectedBitmap: Bitmap? = null

    // 갤러리에서 이미지 하나 선택하는 런처
    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                val bmp = uriToBitmap(uri)
                if (bmp != null) {
                    selectedBitmap = bmp
                    imageView.setImageBitmap(bmp)
                    txtResult.text = "이미지가 선택되었습니다. '판단하기'를 눌러주세요."
                } else {
                    Toast.makeText(this, "이미지를 불러오지 못했습니다.", Toast.LENGTH_SHORT).show()
                }
            }
        }

    @Suppress("DEPRECATION")
    private fun uriToBitmap(uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(contentResolver, uri)
                ImageDecoder.decodeBitmap(source)
            } else {
                MediaStore.Images.Media.getBitmap(contentResolver, uri)
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "uriToBitmap 에러: ${e.message}")
            null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        anomalyDetector = AnomalyDetector(this)

        imageView = findViewById(R.id.imageView)
        btnPickImage = findViewById(R.id.btnPickImage)
        btnDetect = findViewById(R.id.btnDetect)
        txtResult = findViewById(R.id.txtResult)

        // 1) 사진 선택 버튼: 갤러리 열기
        btnPickImage.setOnClickListener {
            // MIME 타입: 이미지
            pickImageLauncher.launch("image/*")
        }

        // 2) 판단하기 버튼: 선택된 비트맵에 대해 detect 실행
        btnDetect.setOnClickListener {
            val bmp = selectedBitmap
            if (bmp == null) {
                Toast.makeText(this, "먼저 사진을 선택하세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            try {
                val score = anomalyDetector.detect(bmp)

                // 🔥 Python에서 구한 최적 threshold 사용 (예: 0.480707)
                val threshold = 0.99f
                val label = if (score >= threshold) "NG (불량)" else "OK (정상)"

                val msg = "점수: $score\n판정: $label"
                txtResult.text = msg
                Log.d("TestResult", msg)

                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Log.e("AppCrash", "에러: ${e.message}", e)
                Toast.makeText(this, "에러 발생: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

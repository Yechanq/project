package com.example.dinov2

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.pytorch.IValue
import org.pytorch.LiteModuleLoader
import org.pytorch.Module
import org.pytorch.torchvision.TensorImageUtils
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class AnomalyDetector(context: Context) {

    private var module: Module? = null

    // 모델 입력 크기 (학습시킬 때 설정한 크기와 동일해야 함, 예: 256x256)
    private val INPUT_WIDTH = 224
    private val INPUT_HEIGHT = 224

    // ImageNet 정규화 수치 (대부분의 모델이 이 값을 사용)
    private val NORM_MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val NORM_STD = floatArrayOf(0.229f, 0.224f, 0.225f)

    init {
        try {
            // assets에 있는 모델을 내부 저장소로 복사 후 로드
            val modelPath = assetFilePath(context, "dinov2.ptl")
            module = LiteModuleLoader.load(modelPath)
            Log.d("AnomalyDetector", "모델 로드 성공")
        } catch (e: IOException) {
            Log.e("AnomalyDetector", "모델 로드 실패", e)
        }
    }

    // 불량 점수(Anomaly Score)를 반환하는 함수
    fun detect(bitmap: Bitmap): Float {
        if (module == null) return -1f

        // 1) HARDWARE Bitmap이면 ARGB_8888로 복사해서 사용
        val safeBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
            Log.d("AnomalyDetector", "HARDWARE Bitmap → ARGB_8888로 변환")
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }

        // 2) 리사이즈는 safeBitmap 기준으로
        val resizedBitmap = Bitmap.createScaledBitmap(
            safeBitmap,
            INPUT_WIDTH,
            INPUT_HEIGHT,
            true
        )

        // 3) 텐서 변환
        val inputTensor = TensorImageUtils.bitmapToFloat32Tensor(
            resizedBitmap,
            NORM_MEAN,
            NORM_STD
        )

        val output = module!!.forward(IValue.from(inputTensor))

        if (!output.isTuple) {
            val tensor = output.toTensor()
            val scores = tensor.dataAsFloatArray
            Log.d("ModelOutput", "[NON-TUPLE] shape=${tensor.shape().contentToString()}")
            Log.d("ModelOutput", "values=${scores.contentToString()}")
            return scores.firstOrNull() ?: -1f
        }

        val tuple = output.toTuple()
        Log.d("AnomalyDetector", "output is Tuple, size=${tuple.size}")

        val t0 = tuple[0].toTensor()
        val d0 = t0.dataAsFloatArray
        Log.d("AnomalyDetector", "t0 shape=${t0.shape().contentToString()}")
        Log.d("AnomalyDetector", "t0 values (first 10)=${d0.take(10)}")

        val t1 = tuple[1].toTensor()
        val d1 = t1.dataAsFloatArray
        Log.d("AnomalyDetector", "t1 shape=${t1.shape().contentToString()}")
        Log.d("AnomalyDetector", "t1 values (first 10)=${d1.take(10)}")

        Log.d("ModelOutput", "출력 개수(t1 기준): ${d1.size}")
        Log.d("ModelOutput", "전체 값(t1 기준): ${d1.contentToString()}")

        // ✅ 이제 t1을 anomaly score로 사용
        return d1.firstOrNull() ?: -1f
    }




    // [Helper] Assets 파일을 내부 저장소로 복사하는 함수 (PyTorch는 Assets 직접 접근 불가)
    @Throws(IOException::class)
    private fun assetFilePath(context: Context, assetName: String): String {
        val file = File(context.filesDir, assetName)
        if (file.exists() && file.length() > 0) {
            return file.absolutePath
        }
        context.assets.open(assetName).use { inputStream ->
            FileOutputStream(file).use { outputStream ->
                val buffer = ByteArray(4 * 1024)
                var read: Int
                while (inputStream.read(buffer).also { read = it } != -1) {
                    outputStream.write(buffer, 0, read)
                }
                outputStream.flush()
            }
        }
        return file.absolutePath
    }
}
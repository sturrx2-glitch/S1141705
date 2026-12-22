package tw.edu.pu.csim.tcyang.s1141705

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import tw.edu.pu.csim.tcyang.s1141705.ui.theme.S1141705Theme

private data class AnimalItem(
    val resId: Int,
    val label: String,
    val targetKey: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            S1141705Theme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ExamScreen(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun ExamScreen(modifier: Modifier = Modifier) {
    val animals = remember {
        listOf(
            AnimalItem(R.drawable.fish, "幸福魚 (fish)", "fish"),
            AnimalItem(R.drawable.sheep, "喜樂羊 (sheep)", "sheep"),
            AnimalItem(R.drawable.dove, "平安鴿 (dove)", "dove")
        )
    }

    // 最初は未選択（null）
    var selectedAnimal by remember { mutableStateOf<AnimalItem?>(null) }

    // 第四問：手書きストローク管理
    val completedPaths = remember { mutableStateListOf<Path>() }
    var currentPath by remember { mutableStateOf<Path?>(null) }
    var drawTick by remember { mutableIntStateOf(0) }
    var statusMessage by remember { mutableStateOf("請在畫布塗鴉，再按「辨識」") }
    var isRecognizing by remember { mutableStateOf(false) }

    // 第五問：ML Kit Ink / Stroke ビルダー
    var inkBuilder by remember { mutableStateOf(Ink.builder()) }
    var strokeBuilder by remember { mutableStateOf<Ink.Stroke.Builder?>(null) }

    // お絵かき・落書き認識モデル（AutoDraw）
    val modelIdentifier = remember {
        try {
            DigitalInkRecognitionModelIdentifier.fromLanguageTag("zxx-Zsym-x-autodraw")
        } catch (_: Exception) {
            null
        }
    }
    val model = remember(modelIdentifier) {
        modelIdentifier?.let { DigitalInkRecognitionModel.builder(it).build() }
    }
    val recognizer = remember(model) {
        model?.let {
            DigitalInkRecognition.getClient(
                DigitalInkRecognizerOptions.builder(it).build()
            )
        }
    }

    DisposableEffect(recognizer) {
        onDispose {
            recognizer?.close()
        }
    }

    val hasStrokes = completedPaths.isNotEmpty() || currentPath != null

    fun clearCanvasAndInk() {
        completedPaths.clear()
        currentPath = null
        inkBuilder = Ink.builder()
        strokeBuilder = null
        isRecognizing = false
        drawTick++
        statusMessage = "請在畫布塗鴉，再按「辨識」"
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 左側：タイトル・お題表示・スクロール可能な動物リスト
        Column(
            modifier = Modifier
                .width(220.dp)
                .fillMaxHeight()
        ) {
            Text("動物塗鴉 (佐藤瑠瑠花)")
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                selectedAnimal?.let { "請畫出 ${it.label}" } ?: "上下捲動，點選動物"
            )
            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(animals) { animal ->
                    Image(
                        painter = painterResource(id = animal.resId),
                        contentDescription = animal.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(130.dp)
                            .clickable {
                                selectedAnimal = animal
                            }
                    )
                }
            }
        }

        // 右側：ボタン・案内文・青枠の Canvas
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    enabled = !isRecognizing,
                    onClick = {
                        val ink = inkBuilder.build()
                        if (!hasStrokes || ink.strokes.isEmpty()) {
                            statusMessage = "請先塗鴉"
                            return@Button
                        }
                        if (selectedAnimal == null) {
                            statusMessage = "請先點選左方動物"
                            return@Button
                        }
                        if (model == null || recognizer == null) {
                            statusMessage = "模型建立失敗"
                            return@Button
                        }

                        isRecognizing = true
                        statusMessage = "正在處理中 ..."

                        RemoteModelManager.getInstance()
                            .download(model, DownloadConditions.Builder().build())
                            .addOnSuccessListener {
                                recognizer.recognize(ink)
                                    .addOnSuccessListener { result ->
                                        isRecognizing = false
                                        if (result.candidates.isNotEmpty()) {
                                            val topCandidate = result.candidates[0].text
                                            val target = selectedAnimal!!.targetKey
                                            val isMatch = topCandidate.equals(target, ignoreCase = true)
                                            statusMessage = if (isMatch) {
                                                "辨識結果: $topCandidate，答對了！"
                                            } else {
                                                "辨識結果: $topCandidate，與題目不符！"
                                            }
                                        } else {
                                            statusMessage = "辨識結果：無法辨識"
                                        }
                                    }
                                    .addOnFailureListener { e ->
                                        isRecognizing = false
                                        statusMessage = "辨識失敗：${e.message}"
                                    }
                            }
                            .addOnFailureListener {
                                isRecognizing = false
                                statusMessage = "模型下載失敗"
                            }
                    }
                ) {
                    Text("辨識")
                }

                Button(
                    onClick = { clearCanvasAndInk() }
                ) {
                    Text("清除")
                }

                Spacer(modifier = Modifier.width(8.dp))
                Text(statusMessage)
            }

            Spacer(modifier = Modifier.height(12.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color.White)
                    .border(2.dp, Color.Blue)
                    .clipToBounds()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val x = offset.x
                                val y = offset.y
                                val t = System.currentTimeMillis()

                                currentPath = Path().apply { moveTo(x, y) }
                                strokeBuilder = Ink.Stroke.builder().apply {
                                    addPoint(Ink.Point.create(x, y, t))
                                }
                                drawTick++
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val x = change.position.x
                                val y = change.position.y
                                val t = System.currentTimeMillis()

                                currentPath?.lineTo(x, y)
                                strokeBuilder?.addPoint(Ink.Point.create(x, y, t))
                                drawTick++
                            },
                            onDragEnd = {
                                currentPath?.let { completedPaths.add(it) }
                                currentPath = null

                                strokeBuilder?.build()?.let { stroke ->
                                    inkBuilder.addStroke(stroke)
                                }
                                strokeBuilder = null
                                drawTick++
                            },
                            onDragCancel = {
                                currentPath = null
                                strokeBuilder = null
                                drawTick++
                            }
                        )
                    }
            ) {
                @Suppress("UNUSED_EXPRESSION")
                drawTick

                val strokeStyle = Stroke(
                    width = 8f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )

                completedPaths.forEach { path ->
                    drawPath(
                        path = path,
                        color = Color.Black,
                        style = strokeStyle
                    )
                }

                currentPath?.let { path ->
                    drawPath(
                        path = path,
                        color = Color.Black,
                        style = strokeStyle
                    )
                }
            }
        }
    }
}
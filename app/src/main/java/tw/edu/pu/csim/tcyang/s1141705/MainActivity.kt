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
    var drawTick by remember { mutableIntStateOf(0) } // ドラッグ中の再描画トリガー
    var statusMessage by remember { mutableStateOf("請在畫布塗鴉，再按「辨識」") }

    val hasStrokes = completedPaths.isNotEmpty() || currentPath != null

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
                    onClick = {
                        if (!hasStrokes) {
                            statusMessage = "請先塗鴉"
                        } else {
                            // 第五問で ML Kit 辨識処理を実装
                            statusMessage = "請在畫布塗鴉，再按「辨識」"
                        }
                    }
                ) {
                    Text("辨識")
                }
                Button(
                    onClick = {
                        completedPaths.clear()
                        currentPath = null
                        drawTick++
                        statusMessage = "請在畫布塗鴉，再按「辨識」"
                    }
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
                                currentPath = Path().apply {
                                    moveTo(offset.x, offset.y)
                                }
                                drawTick++
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                currentPath?.lineTo(change.position.x, change.position.y)
                                drawTick++
                            },
                            onDragEnd = {
                                currentPath?.let { completedPaths.add(it) }
                                currentPath = null
                                drawTick++
                            },
                            onDragCancel = {
                                currentPath = null
                                drawTick++
                            }
                        )
                    }
            ) {
                // drawTick を読んでドラッグ中の線を確実に再描画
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
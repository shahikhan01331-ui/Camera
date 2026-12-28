package ai.venice.camera.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import android.view.TextureView

@Composable
fun CameraScreen(
    previewView: TextureView,
    lastShot: Bitmap?,
    zoom: Float,
    onShutter: () -> Unit,
    onZoomChange: (Float) -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        Column(Modifier.align(Alignment.TopCenter).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${zoom}x", color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1f, 2f, 5f).forEach {
                    Text(
                        "${it.toInt()}x",
                        color = if (zoom == it) Color.Yellow else Color.White,
                        modifier = Modifier.padding(4.dp)
                    )
                }
            }
        }

        Box(
            Modifier.align(Alignment.BottomCenter).padding(32.dp)
                .size(72.dp).background(Color.White, CircleShape)
                .clickable { onShutter() }
        )

        lastShot?.let {
            Image(
                it.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).size(64.dp)
            )
        }
    }
}

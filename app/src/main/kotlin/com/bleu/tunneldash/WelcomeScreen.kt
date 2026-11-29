package com.bleu.tunneldash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin

@Composable
fun WelcomeScreen(accent: Color, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val scroll = rememberSceneScroll(speed = 2.4f)
    val shape = RoundedCornerShape(40.dp)

    Surface(modifier = modifier.fillMaxSize(), color = cs.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Canvas(
                modifier = Modifier
                    .size(168.dp)
                    .clip(shape)
                    .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            ) {
                val s = scroll.value
                drawTunnelScene(accent, s, craftSway = sin(s * 0.7f))
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "Welcome to Tunnel Dash",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = cs.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Dodge the blocks, thread the close calls\nand beat your best score",
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(36.dp))

            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = cs.primary,
                strokeWidth = 2.5.dp
            )
        }
    }
}

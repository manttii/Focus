package com.example.focus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay

@Composable
fun FocusLogo(
    modifier: Modifier = Modifier,
    size: Dp = 100.dp,
    color: Color = Color(0xFFE6E2DD)
) {
    Canvas(modifier = modifier.size(size)) {
        val centerPoint = center
        val radius = size.toPx() / 2f
        val strokeWidth = 2.dp.toPx()

        // Outer geometric circle
        drawCircle(
            color = color.copy(alpha = 0.5f),
            radius = radius - strokeWidth,
            center = centerPoint,
            style = Stroke(width = strokeWidth)
        )

        // Center dot
        drawCircle(
            color = color,
            radius = 4.dp.toPx(),
            center = centerPoint
        )
    }
}

@Composable
fun DelayConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    message: String = "Are you sure you want to change this restriction? Take a moment to reflect before deciding."
) {
    var secondsLeft by remember { mutableStateOf(30) }

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = Color(0xFF1E1E1E), // Matte gray/black background
            tonalElevation = 8.dp,
            modifier = Modifier.width(320.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FocusLogo(size = 60.dp)

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Reflect & Wait",
                    color = Color(0xFFE6E2DD),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Light,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = message,
                    color = Color(0xFF8C8A88),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = if (secondsLeft > 0) "Seconds remaining: $secondsLeft" else "You can now confirm",
                    color = if (secondsLeft > 0) Color(0xFFE6E2DD).copy(alpha = 0.6f) else Color(0xFF4CAF50),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Cancel is always active
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "CANCEL",
                            color = Color(0xFFE6E2DD).copy(alpha = 0.5f),
                            letterSpacing = 1.sp
                        )
                    }

                    // Confirm is only active after countdown completes
                    Button(
                        onClick = onConfirm,
                        enabled = secondsLeft == 0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (secondsLeft == 0) Color(0xFFE6E2DD) else Color(0xFF1E1E1E),
                            contentColor = Color(0xFF121212),
                            disabledContainerColor = Color(0xFF1E1E1E),
                            disabledContentColor = Color(0xFF8C8A88).copy(alpha = 0.3f)
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (secondsLeft == 0) Color.Transparent else Color(0xFF8C8A88).copy(alpha = 0.3f)
                        )
                    ) {
                        Text(
                            text = "CONFIRM",
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }
    }
}

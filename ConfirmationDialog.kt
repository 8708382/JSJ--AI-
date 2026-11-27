package com.jsjai.app.ui.components

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.jsjai.app.ui.theme.JarvisCyan
import com.jsjai.app.ui.theme.JarvisRed
import com.jsjai.app.ui.theme.JarvisSurface

@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JarvisSurface,
        title = {
            Text(
                text = title,
                color = if (isDestructive) JarvisRed else JarvisCyan,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Text(
                text = message,
                color = Color(0xFFCBD5E1),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) JarvisRed else JarvisCyan,
                    contentColor = Color.Black
                )
            ) {
                Text("Allow")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF94A3B8))
            }
        }
    )
}

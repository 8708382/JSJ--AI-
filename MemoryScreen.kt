package com.jsjai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jsjai.app.ui.theme.*

data class MemoryEntry(
    val id: String,
    val category: String, // "USER PREFERENCES" | "CONVERSATION CONTEXT" | "PROJECTS" | "TASKS" | "IMPORTANT FACTS" | "TEMPORARY SESSION"
    val content: String,
    val source: String = "USER",
    val timestamp: String,
    val importance: Int = 5,
    val confidence: Float = 1.0f,
    val isUsedInActiveTurn: Boolean = false
)

@Composable
fun MemoryScreen(
    memories: List<MemoryEntry>,
    onForgetMemory: (String) -> Unit,
    onClearCategory: (String) -> Unit
) {
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = listOf("All", "USER PREFERENCES", "CONVERSATION CONTEXT", "PROJECTS", "TASKS", "IMPORTANT FACTS", "TEMPORARY SESSION")

    val filteredMemories = if (selectedCategory == "All") memories else memories.filter { it.category == selectedCategory }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisBackground)
            .padding(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("V121 MEMORY V3 ARCHITECTURE", color = JarvisGold, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Text("6 Indexed Categories • Credential Scrubbing • Verified Facts", color = JarvisTextSecondary, fontSize = 9.sp)
            }
            Surface(
                color = JarvisGreen.copy(alpha = 0.15f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("SCRUBBER ACTIVE", color = JarvisGreen, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Category Filter Chips (Scrollable row)
        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(if (cat == "All") "ALL" else cat.replace(" ", "\n").take(14), fontSize = 9.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = JarvisGold.copy(alpha = 0.2f),
                        selectedLabelColor = JarvisGold,
                        containerColor = JarvisSurface,
                        labelColor = JarvisTextSecondary
                    )
                )
            }
        }

        if (selectedCategory != "All" && filteredMemories.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { onClearCategory(selectedCategory) }) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = JarvisRed, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear $selectedCategory", color = JarvisRed, fontSize = 10.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Memory Item List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 84.dp)
        ) {
            items(filteredMemories, key = { it.id }) { item ->
                Surface(
                    color = JarvisSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (item.isUsedInActiveTurn) JarvisCyan else Color(0xFF1E293B)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    color = JarvisGold.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = item.category,
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = JarvisGold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }

                                if (item.isUsedInActiveTurn) {
                                    Surface(
                                        color = JarvisCyan.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = "ACTIVE IN TURN",
                                            fontSize = 7.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = JarvisCyan,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Text("★".repeat(item.importance), color = JarvisGold, fontSize = 8.sp)
                            }

                            IconButton(
                                onClick = { onForgetMemory(item.id) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Forget", tint = JarvisTextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(item.content, fontSize = 12.sp, color = JarvisTextPrimary)

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Source: ${item.source} • Conf: ${(item.confidence * 100).toInt()}%", fontSize = 8.sp, color = JarvisTextSecondary)
                            Text(item.timestamp, fontSize = 8.sp, color = JarvisTextSecondary)
                        }
                    }
                }
            }
        }
    }
}

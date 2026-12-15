package com.shortsmaker.app.ui.editor.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shortsmaker.app.domain.model.MotionEffect
import com.shortsmaker.app.ui.theme.ShortsCrimson
import com.shortsmaker.app.ui.theme.StudioSurface
import com.shortsmaker.app.ui.theme.WarmGold

@Composable
fun AddAiSceneDialog(
    selectedSceneNumber: Int,
    totalScenes: Int,
    onDismiss: () -> Unit,
    onConfirm: (
        prompt: String,
        subtitle: String,
        durationMs: Long,
        motionEffect: MotionEffect,
        insertAfterSelected: Boolean
    ) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var durationMs by remember { mutableLongStateOf(3_000L) }
    var motionEffect by remember { mutableStateOf(MotionEffect.KEN_BURNS) }
    var insertAfterSelected by remember { mutableStateOf(true) }
    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = StudioSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Pinned Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = WarmGold
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "AI 장면 새로 만들어 끼워 넣기",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    // Scrollable Form Body (stays fully visible above soft keyboard)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            label = { Text("만들고 싶은 장면 설명 (프롬프트)") },
                            placeholder = { Text("예: 노을 지는 한강 위 반짝이는 윤슬, 시네마틱 분위기") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = subtitle,
                            onValueChange = { subtitle = it },
                            label = { Text("장면 자막 (선택, 비워두면 자막 없음)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Text(
                            text = "기존 클립은 변경되지 않고 새 9:16 AI 클립만 타임라인에 삽입됩니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "삽입 위치",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = insertAfterSelected,
                                onClick = { insertAfterSelected = true },
                                label = {
                                    Text(
                                        if (totalScenes > 0) "#$selectedSceneNumber 클립 바로 뒤" else "첫 클립으로"
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = !insertAfterSelected,
                                onClick = { insertAfterSelected = false },
                                label = { Text("타임라인 맨 뒤") },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = "장면 길이",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(2_000L, 3_000L, 4_000L, 5_000L).forEach { ms ->
                                FilterChip(
                                    selected = durationMs == ms,
                                    onClick = { durationMs = ms },
                                    label = { Text("${ms / 1000}초") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Text(
                            text = "카메라 모션",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(
                                listOf(
                                    MotionEffect.KEN_BURNS,
                                    MotionEffect.ZOOM_IN,
                                    MotionEffect.ZOOM_OUT,
                                    MotionEffect.NONE
                                )
                            ) { effect ->
                                FilterChip(
                                    selected = motionEffect == effect,
                                    onClick = { motionEffect = effect },
                                    label = { Text(effect.label) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    // Pinned Action Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("취소")
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onConfirm(prompt, subtitle, durationMs, motionEffect, insertAfterSelected)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ShortsCrimson),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text("AI 생성 및 삽입", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

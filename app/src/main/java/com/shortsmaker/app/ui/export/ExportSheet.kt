package com.shortsmaker.app.ui.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shortsmaker.app.domain.model.ExportUiState
import com.shortsmaker.app.ui.theme.MintSuccess
import com.shortsmaker.app.ui.theme.ShortsCrimson
import com.shortsmaker.app.ui.theme.StudioSurface
import com.shortsmaker.app.ui.theme.StudioSurfaceVariant
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    exportState: ExportUiState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onShareYouTube: () -> Unit,
    onShareOther: () -> Unit,
    onRetry: () -> Unit
) {
    if (exportState is ExportUiState.Idle) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (exportState) {
                is ExportUiState.Preparing -> {
                    CircularProgressIndicator(color = ShortsCrimson)
                    Text("9:16 쇼츠 렌더링 준비 중", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = exportState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                        Text("취소")
                    }
                }

                is ExportUiState.Exporting -> {
                    Text(
                        text = "${exportState.progressPercent}%",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ShortsCrimson,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text("YouTube Shorts MP4 렌더링 중", style = MaterialTheme.typography.titleLarge)
                    LinearProgressIndicator(
                        progress = { exportState.progressPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = ShortsCrimson,
                        trackColor = StudioSurfaceVariant
                    )
                    Text(
                        text = "${exportState.stage} · 1080×1920 30fps H.264/AAC",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                        Text("렌더링 취소")
                    }
                }

                is ExportUiState.Completed -> {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MintSuccess,
                        modifier = Modifier.size(56.dp)
                    )
                    Text("쇼츠 영상이 완성되었습니다!", style = MaterialTheme.typography.titleLarge)

                    Surface(
                        color = StudioSurfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "포맷: 1080×1920 (9:16) · 30fps · H.264 / AAC",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "길이: %.1f초 · 용량: %.2f MB",
                                    exportState.durationMs / 1000f,
                                    exportState.fileSizeBytes / (1024f * 1024f)
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = if (exportState.galleryUriString != null) {
                                    "갤러리 저장 완료 (Movies/ShortsMaker)"
                                } else {
                                    "앱 내부 저장소에 저장 완료"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MintSuccess
                            )
                        }
                    }

                    Button(
                        onClick = onShareYouTube,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ShortsCrimson)
                    ) {
                        Icon(Icons.Rounded.PlayCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("YouTube Shorts로 바로 업로드", fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onShareOther,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("다른 앱 공유")
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("닫기")
                        }
                    }
                }

                is ExportUiState.Failed -> {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(52.dp)
                    )
                    Text("내보내기에 실패했습니다", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = exportState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                            Text("닫기")
                        }
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = ShortsCrimson)
                        ) {
                            Text("다시 시도")
                        }
                    }
                }

                ExportUiState.Idle -> Unit
            }
        }
    }
}

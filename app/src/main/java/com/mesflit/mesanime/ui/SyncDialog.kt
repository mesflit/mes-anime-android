package com.mesflit.mesanime.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.mesflit.mesanime.ui.theme.MesColors

@Composable
fun SyncDialog(
    onDismiss: () -> Unit,
    onExportCode: () -> Pair<String, Int>,
    onImportCode: (String) -> Result<Int>
) {
    val clipboard = LocalClipboardManager.current
    var codeInput by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MesColors.Card,
            border = BorderStroke(1.dp, MesColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "İlerleme & Favori Aktarımı",
                        color = MesColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Kapat",
                            tint = MesColors.TextMuted
                        )
                    }
                }

                Text(
                    text = "Web sitesindeki (mes-anime) ve bu uygulamadaki izleme geçmişini, kaldığın yerleri ve favorilerini MA1 koduyla cihazlar arasında aktarabilirsin.",
                    color = MesColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedButton(
                    onClick = {
                        val (code, count) = onExportCode()
                        codeInput = code
                        clipboard.setText(AnnotatedString(code))
                        isError = false
                        statusMessage = "✓ Aktarım kodu kopyalandı ($count kayıt)."
                    },
                    border = BorderStroke(1.dp, MesColors.Border),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = MesColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text("Aktarım Kodunu Üret & Kopyala", color = MesColors.TextPrimary)
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it },
                    label = { Text("MA1:... kodu veya JSON yapıştır", color = MesColors.TextMuted) },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MesColors.Accent,
                        unfocusedBorderColor = MesColors.Border,
                        focusedTextColor = MesColors.TextPrimary,
                        unfocusedTextColor = MesColors.TextPrimary,
                        cursorColor = MesColors.Accent,
                        focusedContainerColor = MesColors.Background,
                        unfocusedContainerColor = MesColors.Background
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        onImportCode(codeInput)
                            .onSuccess { count ->
                                isError = false
                                statusMessage = "✓ $count kayıt başarıyla içe aktarıldı!"
                            }
                            .onFailure { err ->
                                isError = true
                                statusMessage = err.message ?: "Kod okunamadı."
                            }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MesColors.Accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text("İçe Aktar", color = Color.White, fontWeight = FontWeight.SemiBold)
                }

                statusMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = msg,
                        color = if (isError) MesColors.Accent else MesColors.OkGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

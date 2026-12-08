package com.mesflit.mesanime.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mesflit.mesanime.ui.theme.MesColors

/** Asks for the day's password (the same one as the web site). */
@Composable
fun LockScreen(
    unlocking: Boolean,
    errorMessage: String?,
    onUnlock: (String) -> Unit,
    onOpenDownloads: () -> Unit
) {
    var password by rememberSaveable { mutableStateOf("") }
    val submit = { if (!unlocking && password.isNotBlank()) onUnlock(password) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MesColors.Card,
            border = BorderStroke(1.dp, MesColors.Border),
            modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "mes-anime",
                    color = MesColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(text = "Günün şifresi", color = MesColors.TextMuted, fontSize = 14.sp)
                OutlinedTextField(
                    value = password,
                    onValueChange = { if (it.length <= 40) password = it },
                    singleLine = true,
                    enabled = !unlocking,
                    placeholder = { Text("XXXX-XXXX-XXXX-XXXX", fontFamily = FontFamily.Monospace) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MesColors.Accent,
                        unfocusedBorderColor = MesColors.Border,
                        focusedTextColor = MesColors.TextPrimary,
                        unfocusedTextColor = MesColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { submit() },
                    enabled = !unlocking && password.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MesColors.Accent, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (unlocking) "Kontrol ediliyor…" else "Gir", fontWeight = FontWeight.Bold)
                }
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = MesColors.TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onOpenDownloads) {
                    Text("İndirilen bölümler (çevrimdışı)", color = MesColors.TextMuted, fontSize = 13.sp)
                }
            }
        }
    }
}

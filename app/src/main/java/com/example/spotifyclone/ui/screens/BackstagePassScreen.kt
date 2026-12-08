package com.example.spotifyclone.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.spotifyclone.R
import com.example.spotifyclone.theme.*

/**
 * BackstagePassScreen:
 * Layar sambutan pertama kali bergaya tiket Backstage Pass Crankr
 * untuk mengisi nickname lokal tanpa login/email/password.
 */
@Composable
fun BackstagePassScreen(
    onConfirmNickname: (String) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nicknameInput by remember { mutableStateOf("") }
    val cleanInput = nicknameInput.trim()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PitchBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        // Header brand bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.crankrlogo),
                    contentDescription = "Crankr Logo",
                    modifier = Modifier.height(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "CRANKR",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = TextWhite
                )
            }
            Text(
                text = "ALL-ACCESS PASS",
                fontFamily = CrankrDisplayFont,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
                color = CrimsonRed
            )
        }

        // Center Backstage Pass Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .clip(RoundedCornerShape(16.dp))
                .background(CardBackground)
                .border(BorderStroke(1.dp, BorderSubtle), RoundedCornerShape(16.dp))
        ) {
            // Top Crimson Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CrimsonRed)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CRANKR BACKSTAGE PASS",
                        fontFamily = CrankrDisplayFont,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                        color = TextWhite
                    )
                    Text(
                        text = "ADMIT ONE",
                        fontFamily = CrankrDisplayFont,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp)
            ) {
                Text(
                    text = "BACKSTAGE PASS LO.",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = TextWhite,
                    lineHeight = 34.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Isi nama panggilan buat tampil di Home & sesi Jam bareng.",
                    fontFamily = CrankrBodyFont,
                    fontSize = 13.sp,
                    color = TextSecondary,
                    lineHeight = 19.sp
                )

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = "NAMA PANGGILAN / ALIAS",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = nicknameInput,
                    onValueChange = { if (it.length <= 24) nicknameInput = it },
                    placeholder = {
                        Text(
                            text = "Contoh: Raka, Astro, Bima...",
                            fontFamily = CrankrBodyFont,
                            fontSize = 13.5.sp,
                            color = TextMuted
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (cleanInput.isNotBlank()) onConfirmNickname(cleanInput)
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CrimsonRed,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                        focusedContainerColor = DarkCharcoal,
                        unfocusedContainerColor = DarkCharcoal,
                        cursorColor = CrimsonRed
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        if (cleanInput.isNotBlank()) {
                            onConfirmNickname(cleanInput)
                        } else {
                            onSkip()
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonRed,
                        contentColor = TextWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = if (cleanInput.isNotBlank()) "GAS MASUK →" else "LANJUT TANPA NAMA →",
                        fontFamily = CrankrDisplayFont,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }

                if (cleanInput.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = "Lewati dulu",
                            fontFamily = CrankrBodyFont,
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    }
                }
            }
        }

        // Bottom privacy note
        Text(
            text = "100% disimpan lokal di perangkat ini • Tanpa email, tanpa password.",
            fontFamily = CrankrBodyFont,
            fontSize = 11.sp,
            color = TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
        )
    }
}

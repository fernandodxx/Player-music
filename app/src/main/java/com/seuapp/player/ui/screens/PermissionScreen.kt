package com.seuapp.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.seuapp.player.R
import com.seuapp.player.ui.theme.OndaColors

@Composable
fun PermissionScreen(
    permanentlyDenied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OndaColors.Surface),
    ) {
        // Soft Tonal Radial Glow at Top
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            OndaColors.Primary.copy(alpha = 0.18f),
                            Color.Transparent,
                        ),
                        center = Offset(x = 540f, y = 0f),
                        radius = 780f,
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Material 3 Expressive Squircle Icon Container with Ambient Glow
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(132.dp)
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        OndaColors.Primary.copy(alpha = 0.22f),
                                        Color.Transparent,
                                    ),
                                ),
                                shape = CircleShape,
                            ),
                    )
                    Surface(
                        modifier = Modifier.size(96.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = OndaColors.SurfaceContainer,
                        border = BorderStroke(1.dp, OndaColors.OnSurface.copy(alpha = 0.10f)),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_library_music),
                                contentDescription = null,
                                tint = OndaColors.Primary,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Acesso às suas músicas",
                    style = MaterialTheme.typography.headlineMedium,
                    color = OndaColors.OnSurface,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (permanentlyDenied) {
                        "A permissão de áudio foi negada. Libere o acesso nas configurações para ouvir suas músicas locais."
                    } else {
                        "Seus áudios ficam apenas no dispositivo. Nenhuma faixa ou dado sai do seu celular."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = OndaColors.OnSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(32.dp))

                Button(
                    onClick = if (permanentlyDenied) onOpenSettings else onRequestPermission,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OndaColors.Primary,
                        contentColor = OndaColors.OnPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (permanentlyDenied) "Abrir configurações" else "Permitir acesso",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

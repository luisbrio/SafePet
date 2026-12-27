package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AuthLogoTerracotta
import com.example.ui.theme.AuthPeachBottom
import com.example.ui.theme.AuthPeachTop
import com.example.ui.theme.DarkAuthPeachBottom
import com.example.ui.theme.DarkAuthPeachTop
import com.example.ui.theme.DarkSkyContainer
import com.example.ui.theme.DarkSkyInk
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PublishOrange
import com.example.ui.theme.SkyDeepInk
import com.example.ui.theme.SkyPastel
import com.example.util.LegalPreferences
import kotlinx.coroutines.launch

private enum class LegalClauseTone {
  PRIMARY,
  TERTIARY,
  SECONDARY,
  SKY,
  NEUTRAL,
}

private data class LegalClause(
  val title: String,
  val body: String,
  val icon: ImageVector,
  val tone: LegalClauseTone,
)

private val SafePetLegalClauses = listOf(
  LegalClause(
    title = "1. Finalidad Exclusiva y Uso Permitido",
    body = "SafePet es una plataforma comunitaria y sin fines de lucro diseñada estrictamente para: (a) reportar y ubicar mascotas perdidas o encontradas; (b) visibilizar avisos ciudadanos de maltrato o abandono animal; (c) consultar clínicas veterinarias cercanas; y (d) promover la adopción responsable y gratuita de animales de compañía.\n\nQueda estrictamente prohibido utilizar la aplicación para la compraventa o crianza comercial de animales, solicitud fraudulenta de dinero o recompensas, suplantación de identidad, acoso, difamación, spam, publicación de contenido violento, ilegal o ajeno al bienestar animal, o cualquier otro fin distinto a los expresamente descritos.",
    icon = Icons.Rounded.Pets,
    tone = LegalClauseTone.PRIMARY,
  ),
  LegalClause(
    title = "2. Descargo Total de Responsabilidad del Creador",
    body = "SafePet actúa únicamente como una herramienta tecnológica de publicación comunitaria entre particulares. El creador, titular y desarrollador de SafePet no verifica presencialmente la identidad de los usuarios ni la veracidad, exactitud o licitud de las publicaciones, fotografías, ubicaciones o mensajes privados.\n\nResponsabilidad exclusiva del usuario por el contenido publicado: cada usuario es el único y directo responsable legal por cada fotografía, video, texto, ubicación o dato que haga público mediante la aplicación. Al publicar, declaras y garantizas que cuentas con los derechos de autor o permisos necesarios sobre el material compartido, que has obtenido el consentimiento correspondiente si aparecen personas identificables o propiedad privada de terceros, y que la información es veraz y lícita. En consecuencia, asumes toda responsabilidad civil, penal o administrativa derivada de contenido falso, ilícito, difamatorio o que vulnere derechos de terceros.\n\nEn la máxima medida permitida por la ley chilena, el creador queda total y expresamente liberado de toda responsabilidad civil, penal, administrativa o contractual por el mal uso que terceros hagan de la aplicación, así como por fraudes, estafas, engaños, delitos, daños, lesiones o conflictos derivados de interacciones o acuerdos celebrados dentro o fuera de la plataforma. El usuario asume íntegramente los riesgos de su uso y se obliga a mantener indemne al creador frente a cualquier reclamo originado por su conducta.",
    icon = Icons.Rounded.Shield,
    tone = LegalClauseTone.TERTIARY,
  ),
  LegalClause(
    title = "3. No Sustituye Denuncias Policiales ni Atención Veterinaria",
    body = "Publicar un reporte en SafePet tiene un carácter meramente informativo y comunitario; NO constituye una denuncia policial, municipal ni judicial formal, ni reemplaza la atención médico-veterinaria de urgencia.\n\nAnte delitos de maltrato o crueldad animal (artículo 291 bis del Código Penal chileno) o situaciones de peligro, debes denunciar directamente ante Carabineros de Chile (133), Policía de Investigaciones (PDI 134), Ministerio Público o la Municipalidad correspondiente.",
    icon = Icons.Rounded.ReportProblem,
    tone = LegalClauseTone.PRIMARY,
  ),
  LegalClause(
    title = "4. Ley N° 21.020 de Tenencia Responsable (Chile)",
    body = "Toda publicación, rescate y adopción realizada mediante SafePet debe cumplir íntegramente con la Ley N° 21.020 sobre Tenencia Responsable de Mascotas y Animales de Compañía (Ley Cholito), su reglamento y las ordenanzas municipales vigentes, incluyendo la prohibición absoluta de abandono y maltrato, la identificación y registro nacional obligatorio mediante microchip, y la entrega responsable sin fines comerciales.",
    icon = Icons.Rounded.Balance,
    tone = LegalClauseTone.SECONDARY,
  ),
  LegalClause(
    title = "5. Privacidad, Geolocalización y Seguridad Personal",
    body = "Para operar, SafePet utiliza tu cuenta de Google para autenticar tu identidad, y procesa el nombre visible, imágenes, videos, textos y ubicación geográfica aproximada o GPS que decidas publicar para ordenar avisos y adopciones por cercanía, conforme a la Ley N° 19.628 sobre Protección de la Vida Privada.\n\nAlmacenamiento temporal y eliminación automática (14 días): las fotografías y videos que compartes se alojan únicamente de forma temporal en infraestructura segura en la nube para mostrar tu publicación mientras permanezca activa y realizar verificaciones automáticas de seguridad. SafePet no vende, cede ni comparte tus fotos ni videos con terceros con fines comerciales o publicitarios. Tras 14 días de inactividad, el caso podrá darse por resuelto o cerrado y sus fotos y videos serán eliminados automáticamente, salvo que antes del vencimiento solicites extender la duración de tu publicación (+7 días por extensión).\n\nPor tu seguridad, no publiques datos sensibles (como tu dirección particular exacta, RUT, teléfonos públicos ni datos bancarios), nunca transfieras dinero por adelantado y coordina cualquier encuentro presencial o entrega en adopción en lugares públicos y acompañados.",
    icon = Icons.Rounded.PrivacyTip,
    tone = LegalClauseTone.SKY,
  ),
  LegalClause(
    title = "6. Moderación por IA, Denuncias y Suspensión",
    body = "Las imágenes subidas pueden ser analizadas automáticamente mediante inteligencia artificial antes de publicarse, exclusivamente para bloquear contenido inapropiado o no relacionado con mascotas y resguardar a la comunidad, sin fines comerciales ni publicidad externa. Asimismo, la comunidad puede denunciar publicaciones sospechosas o fraudulentas: al recibir 1 denuncia la imagen se difumina preventivamente y, al superar 5 denuncias, la publicación se retira automáticamente para revisión.\n\nLa administración se reserva el derecho de eliminar contenidos o suspender cuentas que incumplan estos términos, y de entregar antecedentes a las autoridades competentes ante requerimientos legales o indicios de ilícitos.",
    icon = Icons.Rounded.VerifiedUser,
    tone = LegalClauseTone.NEUTRAL,
  ),
  LegalClause(
    title = "7. Capacidad Legal, Legislación Chilena y Jurisdicción",
    body = "El uso de SafePet está dirigido a personas mayores de 18 años o menores debidamente autorizados por su representante legal. Estos Términos y Condiciones de Uso se rigen exclusivamente por las leyes de la República de Chile, sometiéndose cualquier controversia a la competencia de los Tribunales Ordinarios de Justicia de Chile.",
    icon = Icons.Rounded.Gavel,
    tone = LegalClauseTone.TERTIARY,
  ),
)

@Composable
fun TermsAcceptanceScreen(
  isReadOnly: Boolean,
  onAccepted: () -> Unit = {},
  onBack: () -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val isDark = LocalIsDarkTheme.current

  var isChecked by remember { mutableStateOf(false) }
  var isSaving by remember { mutableStateOf(false) }

  if (isReadOnly) {
    BackHandler { onBack() }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Column(
            modifier = Modifier.widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (isReadOnly) {
              Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp),
                  )
                  Text(
                    text = "Términos vigentes aceptados (v${LegalPreferences.CURRENT_TERMS_VERSION} • Legislación de Chile)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                }
              }
            } else {
              Surface(
                color = if (isChecked) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.background,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                  1.dp,
                  if (isChecked) PublishOrange.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .clickable(enabled = !isSaving) { isChecked = !isChecked },
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                  Checkbox(
                    checked = isChecked,
                    onCheckedChange = { if (!isSaving) isChecked = it },
                    colors = CheckboxDefaults.colors(
                      checkedColor = PublishOrange,
                      checkmarkColor = Color.White,
                      uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("terms_accept_checkbox"),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "He leído y acepto los Términos y Condiciones (v${LegalPreferences.CURRENT_TERMS_VERSION}), mi responsabilidad por cada foto, video o dato que publique, el almacenamiento temporal de 14 días, el descargo del creador y la legislación chilena vigente.",
                    style = MaterialTheme.typography.bodySmall.copy(
                      fontWeight = FontWeight.SemiBold,
                      lineHeight = 18.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }

              Button(
                onClick = {
                  if (isChecked && !isSaving) {
                    isSaving = true
                    scope.launch {
                      LegalPreferences.acceptCurrentTerms(context)
                      isSaving = false
                      onAccepted()
                    }
                  }
                },
                enabled = isChecked && !isSaving,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                  containerColor = PublishOrange,
                  contentColor = Color.White,
                  disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                  disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(54.dp)
                  .testTag("terms_accept_button"),
              ) {
                Text(
                  text = if (isSaving) "Guardando aceptación..." else "Aceptar y continuar",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
              }
            }
          }
        }
      }
    },
    modifier = Modifier
      .fillMaxSize()
      .testTag("terms_acceptance_screen"),
  ) { innerPadding ->
    Box(
      contentAlignment = Alignment.TopCenter,
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      LazyColumn(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .widthIn(max = 580.dp)
          .fillMaxSize()
          .statusBarsPadding()
          .testTag("terms_scroll_list"),
      ) {
        item {
          Surface(
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .background(
                  Brush.verticalGradient(
                    if (isDark) listOf(DarkAuthPeachTop, DarkAuthPeachBottom)
                    else listOf(AuthPeachTop, AuthPeachBottom)
                  )
                )
                .padding(18.dp),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  if (isReadOnly) {
                    IconButton(
                      onClick = onBack,
                      modifier = Modifier.testTag("terms_back_button"),
                    ) {
                      Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver",
                        tint = MaterialTheme.colorScheme.onSurface,
                      )
                    }
                  }
                  Image(
                    painter = painterResource(id = R.drawable.img_safepet_wordmark),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                      .width(124.dp)
                      .aspectRatio(732f / 180f),
                  )
                  Spacer(modifier = Modifier.weight(1f))
                  Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  ) {
                    Text(
                      text = "Chile • v${LegalPreferences.CURRENT_TERMS_VERSION}",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = if (isDark) MaterialTheme.colorScheme.primary else AuthLogoTerracotta,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                  }
                }

                Text(
                  text = "Términos y Condiciones de Uso",
                  style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = MaterialTheme.colorScheme.onSurface,
                )

                Text(
                  text = if (isReadOnly) {
                    "Condiciones legales, privacidad y marco de tenencia responsable aplicables a SafePet en la República de Chile."
                  } else {
                    "Antes de crear tu cuenta o iniciar sesión en SafePet, lee y acepta estas condiciones legales obligatorias."
                  },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        // Featured clickable link card for Ley N° 21.020
        item {
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(16.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Balance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp),
                  )
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Marco Legal: Ley N° 21.020 (Chile)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                  Text(
                    text = "Tenencia Responsable de Mascotas y Animales de Compañía",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f),
                  )
                }
              }

              OutlinedButton(
                onClick = {
                  val opened = LegalPreferences.openExternalLegalUrl(context)
                  if (!opened) {
                    scope.launch {
                      snackbarHostState.showSnackbar(
                        "No se pudo abrir el navegador. Puedes consultar la Ley 21.020 en bcn.cl (norma 1106037)."
                      )
                    }
                  }
                },
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = MaterialTheme.colorScheme.surface,
                  contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("law_21020_link_button"),
              ) {
                Text(
                  text = "Leer Ley N° 21.020 oficial (BCN Chile)",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                  contentDescription = "Abrir enlace oficial de la Ley 21.020",
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }

        items(SafePetLegalClauses, key = { it.title }) { clause ->
          val (badgeColor, badgeTint) = when (clause.tone) {
            LegalClauseTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
            LegalClauseTone.TERTIARY -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
            LegalClauseTone.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
            LegalClauseTone.SKY -> (if (isDark) DarkSkyContainer else SkyPastel) to (if (isDark) DarkSkyInk else SkyDeepInk)
            LegalClauseTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurface
          }
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(16.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(34.dp)
                    .background(badgeColor, CircleShape),
                ) {
                  Icon(
                    imageVector = clause.icon,
                    contentDescription = null,
                    tint = badgeTint,
                    modifier = Modifier.size(18.dp),
                  )
                }
                Text(
                  text = clause.title,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Text(
                text = clause.body,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
      }
    }
  }
}

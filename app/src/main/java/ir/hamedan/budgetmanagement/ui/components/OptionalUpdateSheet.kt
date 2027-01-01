package ir.hamedan.budgetmanagement.ui.components

import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.BudgetApp
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.share.TransactionShareFormatter
import ir.hamedan.budgetmanagement.data.update.StoreLauncher
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Shows the optional "new update" sheet when the manager has one to offer. */
@Composable
fun OptionalUpdatePrompt() {
    val context = LocalContext.current
    val resources = LocalResources.current
    val manager = remember { (context.applicationContext as BudgetApp).container.appUpdateManager }
    val state by manager.state.collectAsState()
    val offer = state.available ?: return

    // Lets the screen (and any due reminder) settle first.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1200)
        ready = true
    }
    if (!ready) return

    OptionalUpdateSheet(
        installed = offer.installedVersion,
        latest = offer.latestVersion.orEmpty(),
        isPersian = LocaleHelper.getLanguage(context) == "fa",
        onUpdate = {
            if (StoreLauncher.open(context, offer.updateUrls)) manager.postponeUpdate()
            else Toast.makeText(context, resources.getString(R.string.update_optional_failed), Toast.LENGTH_LONG).show()
        },
        onLater = manager::postponeUpdate,
        onSkip = manager::skipUpdate
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OptionalUpdateSheet(
    installed: String,
    latest: String,
    isPersian: Boolean,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
    onSkip: () -> Unit
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    fun digits(v: String) = if (isPersian) TransactionShareFormatter.toPersianDigits(v) else v

    ModalBottomSheet(
        // Swipe, outside tap and back all mean "later".
        onDismissRequest = onLater,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            UpdateOrbit()
            Text(
                resources.getString(R.string.update_optional_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                resources.getString(R.string.update_optional_message),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(digits(installed), style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                Text(
                    digits(latest),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onPrimaryContainer,
                    modifier = Modifier.background(colors.primaryContainer, CircleShape).padding(horizontal = 18.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Button(onUpdate, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(18.dp)) {
                Text(resources.getString(R.string.update_optional_now), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(onLater, Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(18.dp)) {
                Text(resources.getString(R.string.update_optional_later))
            }
            TextButton(onSkip) {
                Text(resources.getString(R.string.update_optional_skip), color = colors.onSurfaceVariant)
            }
        }
    }
}

/** A badge that springs in, with small dots circling it; still when animations are off. */
@Composable
private fun UpdateOrbit() {
    val colors = MaterialTheme.colorScheme
    val animate = animationsEnabled()
    val appear = remember { Animatable(if (animate) 0.4f else 1f) }
    LaunchedEffect(animate) {
        if (animate) appear.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
        else appear.snapTo(1f)
    }
    val turn = if (animate) {
        rememberInfiniteTransition(label = "orbit").animateFloat(
            0f, 360f, infiniteRepeatable(tween(14_000, easing = LinearEasing)), label = "turn"
        ).value
    } else 0f

    Box(Modifier.size(144.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().rotate(turn)) {
            val r = size.minDimension / 2f
            drawCircle(colors.primary.copy(alpha = 0.10f), r * 0.92f)
            drawCircle(colors.primary.copy(alpha = 0.14f), r * 0.70f)
            listOf(0f to colors.primary, 130f to colors.tertiary, 235f to colors.secondary).forEach { (deg, color) ->
                val a = deg * PI.toFloat() / 180f
                drawCircle(color, 5.dp.toPx(), center + Offset(cos(a), sin(a)) * (r * 0.92f))
            }
        }
        Box(
            Modifier
                .size(76.dp)
                .graphicsLayer { scaleX = appear.value; scaleY = appear.value }
                .background(Brush.linearGradient(listOf(colors.primary, lerp(colors.primary, colors.tertiary, 0.5f))), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.ArrowUpward, null, Modifier.size(38.dp), tint = colors.onPrimary)
        }
    }
}

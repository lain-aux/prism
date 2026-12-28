package dev.lainaux.prism.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.lainaux.prism.core.RootState
import dev.lainaux.prism.ui.AppState
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import kotlinx.coroutines.launch

/**
 * The root state, in front of the user, with the one action that moves it on.
 *
 * The three ways to not have root are kept apart because the advice differs:
 * no su binary at all means install a root manager, a refusal means allow Prism
 * in the manager that is already there, and an untouched manager just needs the
 * request. Nothing here retries on its own.
 */
@Composable
fun RootGate(state: AppState, modifier: Modifier = Modifier) {
    val colors = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val current = state.rootState
    if (current == RootState.Granted) return

    val title = when (current) {
        RootState.Missing -> "No root manager"
        RootState.Denied -> "Root was refused"
        else -> "Root access needed"
    }
    val body = when (current) {
        RootState.Missing ->
            "Prism reads raw block devices, and this device has no su binary to read them with. " +
                "Install Magisk, KernelSU or APatch, then check again."
        RootState.Denied ->
            "Your root manager turned the request down, so no partitions can be listed. " +
                "Allow Prism in the manager, then ask again."
        else ->
            "Prism reads raw block devices, so it needs root. Your device has a root manager; " +
                "allowing Prism is what makes the partitions and the backup button usable."
    }
    val action = when (current) {
        RootState.Missing -> "Check again"
        RootState.Denied -> "Ask again"
        else -> "Allow root access"
    }

    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
            GlasmioListRow(
                title = title,
                subtitle = body,
                showTopSeparator = false,
                showDisclosure = false,
                titleColor = if (current == RootState.Denied) colors.destructive else Color.Unspecified,
            )
        }
        Spacer(Modifier.height(10.dp))
        GlasmioButton(
            onClick = {
                scope.launch {
                    if (current == RootState.Missing) state.recheckRoot() else state.requestRoot()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            emphasis = GlassEmphasis.Prominent,
            enabled = !state.rootBusy,
        ) {
            Text(if (state.rootBusy) "Asking..." else action, style = MaterialTheme.typography.bodyMedium)
        }
        if (current == RootState.Denied) {
            Spacer(Modifier.height(8.dp))
            GlasmioButton(
                onClick = { scope.launch { state.recheckRoot() } },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.rootBusy,
            ) {
                Text("I allowed it, check again", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

package io.github.derundevu.yaxc.presentation.routing

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.helper.CoreRoutingImportPreview
import io.github.derundevu.yaxc.helper.CoreRoutingImportProfile
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogConfirmButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogDismissButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogOption
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
import io.github.derundevu.yaxc.presentation.designsystem.components.isYaxcTv
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogAction
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcTvFocus

@Composable
fun CoreRoutingImportDialog(
    profiles: List<CoreRoutingImportProfile>,
    preview: CoreRoutingImportPreview?,
    runtimeInboundTag: String,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onProfile: (Long) -> Unit,
    onConfirm: (Set<Int>, Map<String, String>, Map<String, String>, Boolean, Boolean) -> Unit,
) {
    val television = isYaxcTv()
    var selected by remember(preview) { mutableStateOf(emptySet<Int>()) }
    var outbounds by remember(preview) { mutableStateOf(emptyMap<String, String>()) }
    var inbounds by remember(preview, runtimeInboundTag) { mutableStateOf(emptyMap<String, String>()) }
    var replace by remember { mutableStateOf(false) }
    var strategy by remember(preview) { mutableStateOf(false) }
    val selectedRules = remember(preview, selected) { preview?.rules.orEmpty().filter { it.index in selected } }
    val missingMappings = selectedRules.any { rule ->
        rule.outbound?.let { (outbounds[it.tag] ?: it.suggestedTarget) == null } == true ||
            rule.inbounds.any { inbounds[it] != runtimeInboundTag }
    }
    YaxcDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = stringResource(R.string.coreImportTitle),
        dismissOnBackPress = !busy,
        dismissOnClickOutside = !busy,
        confirmButton = {
            YaxcDialogConfirmButton(
                text = stringResource(R.string.coreImportIntoDraft),
                modifier = Modifier.testTag("core-import:confirm").yaxcDialogAction(),
                enabled = !busy && preview != null && !missingMappings && (selected.isNotEmpty() || strategy),
                onClick = { onConfirm(selected, outbounds, inbounds, replace, strategy) },
            )
        },
        dismissButton = {
            YaxcDialogDismissButton(
                text = stringResource(R.string.coreImportCancel),
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.yaxcDialogAction(initialFocus = !busy && (preview != null || profiles.isEmpty())),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.coreImportLead),
                style = MaterialTheme.typography.bodySmall,
                color = YaxcTheme.extendedColors.textMuted,
            )
            if (preview == null) {
                if (profiles.isEmpty() && !busy) {
                    Text(
                        text = stringResource(R.string.coreImportNoProfiles),
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                }
                profiles.forEachIndexed { index, profile ->
                    if (index > 0) YaxcDivider()
                    YaxcDialogOption(
                        selected = false,
                        onClick = { if (!busy) onProfile(profile.id) },
                        initialFocus = !busy && profile.id == profiles.first().id,
                        modifier = Modifier.testTag("core-import:profile:${profile.id}"),
                    ) {
                        Text(
                            text = profile.name.ifBlank { "#${profile.id}" },
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                Text(preview.profile.name.ifBlank { "#${preview.profile.id}" }, style = MaterialTheme.typography.titleSmall)
                Row {
                    TextButton(
                        onClick = { selected = preview.rules.filter { it.problem == null }.map { it.index }.toSet() },
                        enabled = !busy,
                        modifier = Modifier.yaxcDialogAction(),
                    ) {
                        Text(stringResource(R.string.coreImportSelectAll))
                    }
                    TextButton(
                        onClick = { selected = emptySet() },
                        enabled = !busy,
                        modifier = Modifier.yaxcDialogAction(),
                    ) {
                        Text(stringResource(R.string.coreImportSelectNone))
                    }
                }
                if (preview.rules.isEmpty()) Text(stringResource(R.string.coreImportNoRules))
                preview.rules.forEach { rule ->
                    YaxcDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            modifier = Modifier.testTag("core-import:rule:${rule.index}").yaxcTvFocus(),
                            checked = rule.index in selected,
                            enabled = !busy && rule.problem == null,
                            onCheckedChange = { checked -> selected = if (checked) selected + rule.index else selected - rule.index },
                        )
                        Text(stringResource(R.string.coreImportRuleNumber, rule.index + 1))
                    }
                    if (television) Text(rule.json, style = MaterialTheme.typography.bodySmall)
                    else SelectionContainer { Text(rule.json, style = MaterialTheme.typography.bodySmall) }
                    rule.problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
                val references = selectedRules.mapNotNull { it.outbound }.distinctBy { it.tag }
                references.forEach { reference ->
                    YaxcDivider()
                    Text(stringResource(R.string.coreImportMapOutbound, reference.tag), style = MaterialTheme.typography.labelLarge)
                    listOf("proxy", "direct", "block").forEach { target ->
                        ImportChoice(
                            label = stringResource(when (target) { "direct" -> R.string.coreImportDirect; "block" -> R.string.coreImportBlock; else -> R.string.coreImportProxy }),
                            selected = (outbounds[reference.tag] ?: reference.suggestedTarget) == target,
                            enabled = !busy,
                            onClick = { outbounds = outbounds + (reference.tag to target) },
                        )
                    }
                }
                selectedRules.flatMap { it.inbounds }.distinct().forEach { tag ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            modifier = Modifier.yaxcTvFocus(),
                            checked = inbounds[tag] == runtimeInboundTag,
                            enabled = !busy,
                            onCheckedChange = { checked -> inbounds = if (checked) inbounds + (tag to runtimeInboundTag) else inbounds - tag },
                        )
                        Text(stringResource(R.string.coreImportMapInbound, tag, runtimeInboundTag), style = MaterialTheme.typography.bodySmall)
                    }
                }
                YaxcDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        modifier = Modifier.yaxcTvFocus(),
                        checked = strategy,
                        enabled = !busy && preview.domainStrategy != null,
                        onCheckedChange = { strategy = it },
                    )
                    Text(stringResource(R.string.coreImportStrategy, preview.domainStrategy ?: "—"))
                }
                ImportChoice(stringResource(R.string.coreImportAppend), !replace, !busy) { replace = false }
                ImportChoice(stringResource(R.string.coreImportReplace), replace, !busy) { replace = true }
                if (replace) Text(stringResource(R.string.coreImportReplaceLead), style = MaterialTheme.typography.bodySmall)
                if (missingMappings) Text(stringResource(R.string.coreImportMappingRequired), color = MaterialTheme.colorScheme.error)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun ImportChoice(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().yaxcTvFocus().clip(MaterialTheme.shapes.medium)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, enabled = enabled, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalLayoutApi::class)

package com.daryan.tessera.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.daryan.tessera.R
import com.daryan.tessera.config.AptSource
import com.daryan.tessera.config.AptSources
import com.daryan.tessera.config.EnvironmentFile
import com.daryan.tessera.config.HostsFile
import com.daryan.tessera.config.HostsLine
import com.daryan.tessera.config.RcLine
import com.daryan.tessera.config.ResolvConf
import com.daryan.tessera.config.ResolvLine
import com.daryan.tessera.config.ShellRc
import com.daryan.tessera.container.ConfigKind

/**
 * The form for a [kind] of file. Works on text in and text out: [text] is parsed, edits are
 * rendered back through [onText]. The models only rewrite lines the form changed.
 */
@Composable
fun ConfigForm(kind: ConfigKind, text: String, onText: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        when (kind) {
            ConfigKind.SHELL -> ShellForm(ShellRc.parse(text)) { onText(it.render()) }
            ConfigKind.ENVIRONMENT -> EnvironmentForm(EnvironmentFile.parse(text)) { onText(it.render()) }
            ConfigKind.SOURCES -> SourcesForm(AptSources.parse(text)) { onText(it.render()) }
            ConfigKind.RESOLV -> ResolvForm(ResolvConf.parse(text)) { onText(it.render()) }
            ConfigKind.HOSTS -> HostsForm(HostsFile.parse(text)) { onText(it.render()) }
            ConfigKind.TEXT -> {}
        }
    }
}

/** Why [text] can't be saved from the form, or null when it's fine. */
@StringRes
fun formProblem(kind: ConfigKind, text: String): Int? = when (kind) {
    ConfigKind.SHELL -> ShellRc.parse(text).lines.let { lines ->
        when {
            lines.any { it is RcLine.Export && it.key.isEmpty() } -> R.string.configforms_error_variable_name
            lines.any { it is RcLine.Alias && it.name.isEmpty() } -> R.string.configforms_error_alias_name
            else -> null
        }
    }
    ConfigKind.ENVIRONMENT -> R.string.configforms_error_variable_name.takeIf { EnvironmentFile.parse(text).lines.any { it is RcLine.Export && it.key.isEmpty() } }
    ConfigKind.SOURCES -> AptSources.parse(text).sources.let { s ->
        when {
            s.any { it.uris.isBlank() } -> R.string.configforms_error_source_address
            s.any { it.suites.isBlank() } -> R.string.configforms_error_source_release
            s.any { it.components.isEmpty() } -> R.string.configforms_error_source_component
            s.any { it.types.isEmpty() } -> R.string.configforms_error_source_type
            else -> null
        }
    }
    else -> null
}

// ---------------------------------------------------------------- shell rc

@Composable
private fun ShellForm(rc: ShellRc, onChange: (ShellRc) -> Unit) {
    fun set(i: Int, line: RcLine?) = onChange(rc.copy(lines = rc.lines.toMutableList().also { if (line == null) it.removeAt(i) else it[i] = line }))

    Section(
        stringResource(R.string.configforms_shell_section),
        stringResource(R.string.configforms_shell_hint),
    )
    rc.lines.forEachIndexed { i, line ->
        if (line is RcLine.Export) {
            PairRow(line.key, stringResource(R.string.configforms_name_label), line.value, stringResource(R.string.configforms_value_label), onFirst = { set(i, line.copy(key = it.filter(::isNameChar))) },
                onSecond = { set(i, line.copy(value = it)) }, onDelete = { set(i, null) }, firstWeight = 0.4f)
        }
    }
    AddButton(stringResource(R.string.configforms_add_variable)) { onChange(rc.copy(lines = rc.lines + RcLine.Export("", ""))) }

    Section(
        stringResource(R.string.configforms_aliases_section),
        stringResource(R.string.configforms_aliases_hint),
    )
    rc.lines.forEachIndexed { i, line ->
        if (line is RcLine.Alias) {
            PairRow(line.name, stringResource(R.string.configforms_name_label), line.command, stringResource(R.string.configforms_command_label), onFirst = { set(i, line.copy(name = it.filterNot(Char::isWhitespace))) },
                onSecond = { set(i, line.copy(command = it)) }, onDelete = { set(i, null) }, firstWeight = 0.3f)
        }
    }
    AddButton(stringResource(R.string.configforms_add_alias)) { onChange(rc.copy(lines = rc.lines + RcLine.Alias("", ""))) }

    if (rc.otherCount > 0) KeptNote(pluralStringResource(R.plurals.configforms_shell_other_lines, rc.otherCount, rc.otherCount))
}

private fun isNameChar(c: Char) = c.isLetterOrDigit() || c == '_'

@Composable
private fun EnvironmentForm(env: EnvironmentFile, onChange: (EnvironmentFile) -> Unit) {
    fun set(i: Int, line: RcLine?) = onChange(env.copy(lines = env.lines.toMutableList().also { if (line == null) it.removeAt(i) else it[i] = line }))
    Section(
        stringResource(R.string.configforms_environment_section),
        stringResource(R.string.configforms_environment_hint),
    )
    env.lines.forEachIndexed { i, line ->
        if (line is RcLine.Export) {
            PairRow(line.key, stringResource(R.string.configforms_name_label), line.value, stringResource(R.string.configforms_value_label), onFirst = { set(i, line.copy(key = it.filter(::isNameChar))) },
                onSecond = { set(i, line.copy(value = it)) }, onDelete = { set(i, null) }, firstWeight = 0.4f)
        }
    }
    AddButton(stringResource(R.string.configforms_add_variable)) { onChange(env.copy(lines = env.lines + RcLine.Export("", ""))) }
}

// ---------------------------------------------------------------- apt sources

@Composable
private fun SourcesForm(model: AptSources, onChange: (AptSources) -> Unit) {
    fun set(i: Int, s: AptSource?) = onChange(model.copy(sources = model.sources.toMutableList().also { if (s == null) it.removeAt(i) else it[i] = s }))

    Section(
        stringResource(R.string.configforms_sources_section),
        stringResource(R.string.configforms_sources_hint),
    )
    val newSource = stringResource(R.string.configforms_new_source)
    val onLabel = stringResource(R.string.configforms_on)
    val offLabel = stringResource(R.string.configforms_off)
    val appsLabel = stringResource(R.string.configforms_packages_apps)
    val sourceLabel = stringResource(R.string.configforms_packages_source)
    model.sources.forEachIndexed { i, s ->
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.uris.substringAfter("://").ifBlank { newSource }, style = MaterialTheme.typography.titleMedium)
                        Text(if (s.enabled) onLabel else offLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = s.enabled, onCheckedChange = { set(i, s.copy(enabled = it)) })
                    IconButton(onClick = { set(i, null) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.configforms_delete_source)) }
                }
                Spacer(Modifier.height(8.dp))
                Field(s.uris, stringResource(R.string.configforms_address_label), { set(i, s.copy(uris = it.trim())) })
                Field(s.suites, stringResource(R.string.configforms_releases_label), { set(i, s.copy(suites = it)) })
                Label(stringResource(R.string.configforms_components_label))
                val components = (AptSources.KNOWN_COMPONENTS + s.components).distinct()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    components.forEach { c ->
                        FilterChip(selected = c in s.components, label = { Text(c) }, onClick = {
                            set(i, s.copy(components = if (c in s.components) s.components - c else components.filter { it in s.components || it == c }))
                        })
                    }
                }
                Label(stringResource(R.string.configforms_packages_label))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("deb" to appsLabel, "deb-src" to sourceLabel).forEach { (t, label) ->
                        FilterChip(selected = t in s.types, label = { Text(label) }, onClick = {
                            set(i, s.copy(types = if (t in s.types) s.types - t else listOf("deb", "deb-src").filter { it in s.types || it == t }))
                        })
                    }
                }
                Field(s.signedBy, stringResource(R.string.configforms_signing_key_label), { set(i, s.copy(signedBy = it.trim())) })
            }
        }
    }
    AddButton(stringResource(R.string.configforms_add_source)) { onChange(model.copy(sources = model.sources + AptSource(suites = model.sources.firstOrNull()?.suites?.substringBefore(' ') ?: "trixie"))) }
}

// ---------------------------------------------------------------- resolv.conf, hosts

@Composable
private fun ResolvForm(model: ResolvConf, onChange: (ResolvConf) -> Unit) {
    fun set(i: Int, l: ResolvLine?) = onChange(model.copy(lines = model.lines.toMutableList().also { if (l == null) it.removeAt(i) else it[i] = l }))
    Section(
        stringResource(R.string.configforms_resolv_section),
        stringResource(R.string.configforms_resolv_hint),
    )
    model.lines.forEachIndexed { i, l ->
        if (l is ResolvLine.Server) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(l.address, { set(i, ResolvLine.Server(it.trim())) }, label = { Text(stringResource(R.string.configforms_server_address_label)) },
                    singleLine = true, textStyle = mono(), modifier = Modifier.weight(1f).padding(vertical = 4.dp))
                IconButton(onClick = { set(i, null) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_remove)) }
            }
        }
    }
    AddButton(stringResource(R.string.configforms_add_server)) { onChange(model.copy(lines = model.lines + ResolvLine.Server(""))) }
    val other = model.lines.count { it is ResolvLine.Other && it.text.isNotBlank() }
    if (other > 0) KeptNote(pluralStringResource(R.plurals.configforms_resolv_other_lines, other, other))
}

@Composable
private fun HostsForm(model: HostsFile, onChange: (HostsFile) -> Unit) {
    fun set(i: Int, l: HostsLine?) = onChange(model.copy(lines = model.lines.toMutableList().also { if (l == null) it.removeAt(i) else it[i] = l }))
    Section(
        stringResource(R.string.configforms_hosts_section),
        stringResource(R.string.configforms_hosts_hint),
    )
    model.lines.forEachIndexed { i, l ->
        if (l is HostsLine.Entry) {
            PairRow(l.address, stringResource(R.string.configforms_address_label), l.names, stringResource(R.string.configforms_names_label), onFirst = { set(i, l.copy(address = it.trim())) },
                onSecond = { set(i, l.copy(names = it)) }, onDelete = { set(i, null) }, firstWeight = 0.45f)
        }
    }
    AddButton(stringResource(R.string.configforms_add_host)) { onChange(model.copy(lines = model.lines + HostsLine.Entry("", ""))) }
}

// ---------------------------------------------------------------- pieces

@Composable
private fun Section(title: String, hint: String) {
    Spacer(Modifier.height(20.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
private fun mono() = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)

@Composable
private fun Field(value: String, label: String, onValue: (String) -> Unit) {
    OutlinedTextField(value, onValue, label = { Text(label) }, singleLine = true, textStyle = mono(),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
}

@Composable
private fun PairRow(
    first: String, firstLabel: String, second: String, secondLabel: String,
    onFirst: (String) -> Unit, onSecond: (String) -> Unit, onDelete: () -> Unit, firstWeight: Float,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        OutlinedTextField(first, onFirst, label = { Text(firstLabel) }, singleLine = true, textStyle = mono(), modifier = Modifier.weight(firstWeight))
        Spacer(Modifier.width(8.dp))
        OutlinedTextField(second, onSecond, label = { Text(secondLabel) }, singleLine = true, textStyle = mono(), modifier = Modifier.weight(1f - firstWeight))
        IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_remove)) }
    }
}

@Composable
private fun AddButton(label: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = Modifier.padding(top = 4.dp)) {
        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun KeptNote(text: String) {
    Spacer(Modifier.height(20.dp))
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

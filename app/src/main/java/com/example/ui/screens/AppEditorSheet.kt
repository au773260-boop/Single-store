package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppCategory
import com.example.data.StoreApp

private val ACCENT_SWATCHES = listOf(
    "#1A4B8C",
    "#0D8A5E",
    "#C85A32",
    "#6D28D9",
    "#0F766E",
    "#B45309"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppEditorSheet(
    existingApp: StoreApp?,
    isSaving: Boolean,
    defaultDeveloperName: String,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        tagline: String,
        description: String,
        developerName: String,
        category: AppCategory,
        version: String,
        sizeLabel: String,
        downloadUrl: String,
        iconUrl: String,
        accentHex: String,
        published: Boolean,
        featured: Boolean
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    BackHandler(onBack = onDismiss)

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(existingApp) { mutableStateOf(existingApp?.title ?: "") }
    var tagline by remember(existingApp) { mutableStateOf(existingApp?.tagline ?: "") }
    var description by remember(existingApp) { mutableStateOf(existingApp?.description ?: "") }
    var developerName by remember(existingApp) {
        mutableStateOf(existingApp?.developerName ?: defaultDeveloperName)
    }
    var category by remember(existingApp) {
        mutableStateOf(existingApp?.resolvedCategory ?: AppCategory.PRODUCTIVITY)
    }
    var version by remember(existingApp) { mutableStateOf(existingApp?.version ?: "1.0.0") }
    var sizeLabel by remember(existingApp) { mutableStateOf(existingApp?.sizeLabel ?: "14 MB") }
    var downloadUrl by remember(existingApp) { mutableStateOf(existingApp?.downloadUrl ?: "https://") }
    var iconUrl by remember(existingApp) { mutableStateOf(existingApp?.iconUrl ?: "") }
    var accentHex by remember(existingApp) { mutableStateOf(existingApp?.accentHex ?: ACCENT_SWATCHES.first()) }
    var published by remember(existingApp) { mutableStateOf(existingApp?.published ?: true) }
    var featured by remember(existingApp) { mutableStateOf(existingApp?.featured ?: false) }

    val cleanDownload = downloadUrl.trim()
    val cleanIcon = iconUrl.trim()
    val isDownloadValid = cleanDownload.length >= 10 && cleanDownload.startsWith("https://")
    val isIconValid = cleanIcon.isEmpty() || cleanIcon.startsWith("https://")
    val isFormValid = title.isNotBlank() &&
        tagline.isNotBlank() &&
        description.isNotBlank() &&
        developerName.isNotBlank() &&
        version.isNotBlank() &&
        sizeLabel.isNotBlank() &&
        isDownloadValid &&
        isIconValid

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        if (existingApp == null) R.string.action_list_app else R.string.action_edit_app
                    ),
                    style = MaterialTheme.typography.headlineSmall
                )
                if (existingApp != null && onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("editor_delete_app_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = { Text("App name") },
                placeholder = { Text("e.g. DayCraft Planner") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_title_input")
            )

            OutlinedTextField(
                value = tagline,
                onValueChange = { if (it.length <= 120) tagline = it },
                label = { Text("Short tagline") },
                placeholder = { Text("One-line summary shown in store cards") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_tagline_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 2000) description = it },
                label = { Text("Full description") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_description_input")
            )

            OutlinedTextField(
                value = developerName,
                onValueChange = { if (it.length <= 80) developerName = it },
                label = { Text("Publisher / Developer") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_developer_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = version,
                    onValueChange = { if (it.length <= 24) version = it },
                    label = { Text("Version") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("app_version_input")
                )
                OutlinedTextField(
                    value = sizeLabel,
                    onValueChange = { if (it.length <= 24) sizeLabel = it },
                    label = { Text("Size") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("app_size_input")
                )
            }

            OutlinedTextField(
                value = downloadUrl,
                onValueChange = { if (it.length <= 500) downloadUrl = it },
                label = { Text("Download / Store URL (https://...)") },
                placeholder = { Text("GitHub Releases, Firebase Storage, R2, or Drive link") },
                isError = downloadUrl.isNotBlank() && !isDownloadValid,
                supportingText = {
                    if (downloadUrl.isNotBlank() && !isDownloadValid) {
                        Text("Must be a valid https:// URL")
                    } else {
                        Text("Supports external HTTPS links or cloud storage URLs")
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_download_url_input")
            )

            OutlinedTextField(
                value = iconUrl,
                onValueChange = { if (it.length <= 500) iconUrl = it },
                label = { Text("Icon image URL (optional https://...)") },
                isError = !isIconValid,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_icon_url_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Category", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Badge color", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ACCENT_SWATCHES.forEach { hex ->
                        val color = Color(android.graphics.Color.parseColor(hex))
                        val isSelected = accentHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { accentHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected color",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Published (visible to everyone)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = published, onCheckedChange = { published = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Featured in top spotlight", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = featured, onCheckedChange = { featured = it })
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        onSave(
                            title, tagline, description, developerName, category,
                            version, sizeLabel, downloadUrl, iconUrl, accentHex,
                            published, featured
                        )
                    },
                    enabled = isFormValid && !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("save_app_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.components.MeyIcons
import com.example.ui.components.MonochromePillButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmokedChip
import com.example.ui.components.SmokedGlassCard
import com.example.ui.theme.ActivePillBg
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.SignalDanger
import com.example.ui.theme.SignalReady
import com.example.ui.theme.SmokedDeep
import com.example.ui.theme.TextDimmed
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.MeyStudioViewModel
import com.example.viewmodel.StoryStudioState

private data class StoryPreset(
    val id: String,
    val label: String,
    val prompt: String
)

private val storyPresets = listOf(
    StoryPreset(
        id = "horror_ideas",
        label = "5 Horror Ideas",
        prompt = "បង្កើតគំនិតរឿងខ្មោចខ្មែរបែបភ័យរន្ធត់ចំនួន ៥ រឿងខ្លីៗ សម្រាប់វីដេអូ Reels/TikTok ដោយមានចំណងជើងទាក់ទាញ និងចំណុចភ័យខ្លាចនីមួយៗ។"
    ),
    StoryPreset(
        id = "mystery_twists",
        label = "5 Mystery Twists",
        prompt = "សរសេរគំនិតរឿងអាថ៌កំបាំងបែបល្បិចកល (Plot Twists) ចំនួន ៥ ជាភាសាខ្មែរ ដែលធ្វើឱ្យអ្នកទស្សនាភ្ញាក់ផ្អើលនៅចុងបញ្ចប់។"
    ),
    StoryPreset(
        id = "comedy_ideas",
        label = "5 Comedy Ideas",
        prompt = "បង្កើតគំនិតវីដេអូកំប្លែងខ្លីៗបែបជីវភាពខ្មែរប្រចាំថ្ងៃចំនួន ៥ ឈុត ដែលកំប្លែងធម្មជាតិ និងងាយស្រួលផលិត។"
    ),
    StoryPreset(
        id = "full_script_5min",
        label = "5-Min Full Script",
        prompt = "សរសេរស្គ្រីបរឿងពេញរយៈពេល ៥ នាទីជាភាសាខ្មែរ (មានឈុតបើកឆាក សាច់រឿងកណ្តាល ចំណុចកំពូល និងសារបញ្ចប់) សម្រាប់ការនិទានរឿងសំឡេង AI Voiceover។"
    ),
    StoryPreset(
        id = "reels_caption",
        label = "Reels Caption + Hashtags",
        prompt = "សរសេរ Caption ទាក់ទាញសម្រាប់ Facebook Reels / TikTok ជាភាសាខ្មែរ ចំនួន ៣ ជម្រើស រួមជាមួយ Hashtags ពេញនិយមសម្រាប់រឿងខ្មោច និងរឿងនិទាន។"
    )
)

@Composable
fun StoryStudioScreen(
    state: StoryStudioState,
    viewModel: MeyStudioViewModel,
    availableWidthDp: Int,
    onSendToVoice: () -> Unit,
    onUseArtInCover: () -> Unit
) {
    val isTwoCol = availableWidthDp >= 720
    if (isTwoCol) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1.0f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StoryPromptCard(state, viewModel)
                ConceptArtCard(state, viewModel, onUseArtInCover)
            }
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StoryResultCard(state, viewModel, onSendToVoice)
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StoryPromptCard(state, viewModel)
            StoryResultCard(state, viewModel, onSendToVoice)
            ConceptArtCard(state, viewModel, onUseArtInCover)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoryPromptCard(
    state: StoryStudioState,
    viewModel: MeyStudioViewModel
) {
    SmokedGlassCard(elevated = true) {
        SectionHeader(
            title = "Gemini AI Khmer Story Studio",
            subtitle = "1-click Khmer prompts via gemini-4-hydrogen & flash-lite failover"
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = state.customPrompt,
            onValueChange = viewModel::updateStoryCustomPrompt,
            label = { Text("Optional Topic / Setting (Khmer or English)") },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = NotoSansKhmerFamily,
                color = TextPrimary
            ),
            minLines = 2,
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ActivePillBg,
                unfocusedBorderColor = GlassBorder,
                focusedLabelColor = TextPrimary,
                unfocusedLabelColor = TextDimmed
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("story_topic_input")
        )

        Spacer(Modifier.height(12.dp))
        Text("Quick 1-Click Presets", style = MaterialTheme.typography.bodyMedium, color = TextDimmed)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            storyPresets.forEach { preset ->
                SmokedChip(
                    label = preset.label,
                    selected = state.activePresetId == preset.id,
                    icon = MeyIcons.StorySparkle,
                    onClick = { viewModel.runStoryPreset(preset.id, preset.prompt) },
                    testTag = "story_preset_${preset.id}"
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        val activePreset = storyPresets.firstOrNull { it.id == state.activePresetId } ?: storyPresets.first()
        MonochromePillButton(
            text = if (state.isGeneratingText) "Generating Khmer Story..." else "Generate (${activePreset.label})",
            icon = MeyIcons.StorySparkle,
            loading = state.isGeneratingText,
            onClick = { viewModel.runStoryPreset(activePreset.id, activePreset.prompt) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "generate_story_button"
        )

        state.statusMessage?.let {
            Spacer(Modifier.height(8.dp))
            Text(text = it, style = MaterialTheme.typography.labelMedium, color = SignalReady)
        }
        state.errorMessage?.let {
            Spacer(Modifier.height(8.dp))
            Text(text = it, style = MaterialTheme.typography.labelMedium, color = SignalDanger)
        }
    }
}

@Composable
private fun StoryResultCard(
    state: StoryStudioState,
    viewModel: MeyStudioViewModel,
    onSendToVoice: () -> Unit
) {
    SmokedGlassCard {
        SectionHeader(
            title = "Generated Khmer Output",
            subtitle = "Ready for Khmer AI Voiceover & Subtitle Studio"
        )
        Spacer(Modifier.height(10.dp))

        if (state.generatedText.isNotBlank()) {
            Text(
                text = state.generatedText,
                fontFamily = NotoSansKhmerFamily,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )
            Spacer(Modifier.height(14.dp))
            MonochromePillButton(
                text = "Send to Khmer Voice",
                icon = MeyIcons.SendForward,
                onClick = {
                    viewModel.sendStoryToVoiceStudio()
                    onSendToVoice()
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "send_to_khmer_voice_button"
            )
        } else {
            Text(
                text = "Tap any 1-click preset chip above to generate natural Khmer horror, mystery, comedy, or 5-minute narration scripts.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextDimmed
            )
        }
    }
}

@Composable
private fun ConceptArtCard(
    state: StoryStudioState,
    viewModel: MeyStudioViewModel,
    onUseArtInCover: () -> Unit
) {
    SmokedGlassCard {
        SectionHeader(
            title = "Concept Art Preview",
            subtitle = "gemini-nano-banana-2.1 optional scene frame"
        )
        Spacer(Modifier.height(10.dp))
        MonochromePillButton(
            text = if (state.isGeneratingArt) "Rendering Artwork..." else "Generate Concept Art",
            icon = MeyIcons.ImagePicker,
            loading = state.isGeneratingArt,
            secondary = true,
            onClick = { viewModel.generateConceptArtPreview() },
            modifier = Modifier.fillMaxWidth(),
            testTag = "generate_concept_art_button"
        )

        state.conceptArtFile?.let { art ->
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SmokedDeep)
                    .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            ) {
                AsyncImage(
                    model = art,
                    contentDescription = "Gemini concept art preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.height(10.dp))
            MonochromePillButton(
                text = "Animate in Cover Mode 2",
                icon = MeyIcons.CoverStage,
                onClick = {
                    viewModel.useFileAsCoverImage(art, art.name)
                    onUseArtInCover()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

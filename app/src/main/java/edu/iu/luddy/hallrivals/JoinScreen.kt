package edu.iu.luddy.hallrivals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.iu.luddy.hallrivals.ui.theme.HallRivalsTheme
import java.util.Locale

@Composable
fun JoinScreen(
    locationReading: HallReading = HallReading(),
    onUseLocation: (() -> Unit)? = null,
    onJoin: (hallId: String, displayName: String) -> Unit
) {
    var displayName by rememberSaveable { mutableStateOf("") }
    var manualHall by rememberSaveable { mutableStateOf<String?>(null) }
    var nameError by rememberSaveable { mutableStateOf(false) }
    val selectedHall = manualHall ?: locationReading.hallName ?: residenceHallNames.first()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = 24.dp)) {
            Column(
                modifier = Modifier.weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 24.dp)
            ) {
                HallRivalsWordmark()
                Spacer(Modifier.height(56.dp))

                Text(
                    text = "Which hall are you playing for?",
                    style = MaterialTheme.typography.headlineLarge
                )
                Spacer(Modifier.height(24.dp))

                JoinLabel("DISPLAY NAME")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        if (it.isNotBlank()) nameError = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Your name", fontWeight = FontWeight.SemiBold) },
                    singleLine = true,
                    isError = nameError,
                    shape = MaterialTheme.shapes.medium,
                    colors = joinFieldColors()
                )
                if (nameError) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Enter your display name.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(24.dp))

                JoinLabel("RESIDENCE HALL")
                Spacer(Modifier.height(8.dp))
                ResidenceHallDropdown(selectedHall) { manualHall = it }
                if (onUseLocation != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = locationReading.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = {
                        manualHall = null
                        onUseLocation()
                    }) {
                        Text("Use my location", color = MaterialTheme.colorScheme.secondary)
                    }
                }
                Spacer(Modifier.height(24.dp))

                HallNameplate(selectedHall)
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val name = displayName.trim()
                    if (name.isEmpty()) {
                        nameError = true
                    } else {
                        onJoin(selectedHall, name)
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Join $selectedHall", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Unofficial student project",
                modifier = Modifier.align(Alignment.CenterHorizontally),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResidenceHallDropdown(selectedHall: String, onHallSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = "$selectedHall ▾",
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            shape = MaterialTheme.shapes.medium,
            colors = joinFieldColors()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            residenceHallNames.forEach { hall ->
                val selected = hall == selectedHall
                val colors = MaterialTheme.colorScheme
                DropdownMenuItem(
                    modifier = Modifier.background(if (selected) colors.primary else Color.Transparent),
                    text = {
                        Text(
                            text = hall,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (selected) colors.onPrimary else colors.onSurface
                        )
                    },
                    onClick = {
                        onHallSelected(hall)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun JoinLabel(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun joinFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    errorContainerColor = MaterialTheme.colorScheme.surface,
    focusedBorderColor = MaterialTheme.colorScheme.secondary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurface,
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = MaterialTheme.colorScheme.secondary
)

@Composable
private fun HallNameplate(hall: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.heightIn(min = 78.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            JoinLabel("NAMEPLATE")
            Text(
                text = hall.uppercase(Locale.ROOT),
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp
                )
            )
        }
    }
}

@Composable
internal fun HallRivalsWordmark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.hall_rivals_logo),
            contentDescription = null,
            modifier = Modifier.size(44.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text("Hall ", style = MaterialTheme.typography.titleLarge)
        Text(
            text = "Rivals",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Preview(widthDp = 393, heightDp = 852)
@Composable
private fun JoinScreenPreview() {
    HallRivalsTheme {
        JoinScreen { _, _ -> }
    }
}

package com.himinima.aetherbrowser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text as M3Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun interestIcon(interest: Interest): ImageVector = when (interest) {
    Interest.TECH -> Icons.Rounded.Devices
    Interest.GAMES -> Icons.Rounded.SportsEsports
    Interest.SPORT -> Icons.Rounded.SportsSoccer
    Interest.MOVIES -> Icons.Rounded.Movie
    Interest.MUSIC -> Icons.Rounded.MusicNote
    Interest.SCIENCE -> Icons.Rounded.Science
    Interest.TRAVEL -> Icons.Rounded.Flight
    Interest.FOOD -> Icons.Rounded.Restaurant
}

@Composable
fun InterestPicker(
    selected: Set<Interest>,
    onToggle: (Interest) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Interest.entries.toList().chunked(2).forEach { pair ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { interest ->
                    InterestChip(
                        interest = interest,
                        selected = interest in selected,
                        onClick = { onToggle(interest) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun InterestChip(
    interest: Interest,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val borderColor = if (selected) primary.copy(alpha = 0.65f)
    else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    val fill = if (selected) primary.copy(alpha = 0.16f)
    else MaterialTheme.colorScheme.surface.copy(alpha = 0.66f)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(fill)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = interestIcon(interest),
            contentDescription = null,
            tint = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        M3Text(
            text = Loc.translate(interest.title),
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 2
        )
    }
}

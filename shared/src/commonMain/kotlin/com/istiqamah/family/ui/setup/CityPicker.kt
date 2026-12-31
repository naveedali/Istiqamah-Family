package com.istiqamah.family.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.istiqamah.family.i18n.placeName
import com.istiqamah.family.i18n.t
import com.istiqamah.family.prayer.City
import com.istiqamah.family.prayer.CityDirectory
import com.istiqamah.family.ui.theme.IfColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The [popular] cities until the parent types, then a search of every bundled place. */
@Composable
internal fun CityPicker(query: String, onQueryChange: (String) -> Unit, popular: List<City>, onChoose: (City) -> Unit) {
    // Null while the first search is still loading the list.
    var results by remember { mutableStateOf<List<City>?>(popular) }
    var directory by remember { mutableStateOf<CityDirectory?>(null) }
    val list = rememberLazyListState()

    LaunchedEffect(Unit) { directory = withContext(Dispatchers.Default) { CityDirectory.load() } }
    LaunchedEffect(query, directory) {
        if (query.isBlank()) {
            results = popular
        } else {
            val cities = directory
            if (cities == null) {
                results = null
                return@LaunchedEffect
            }
            delay(120) // Let fast typing finish before searching.
            results = withContext(Dispatchers.Default) { cities.search(query) }
        }
        list.scrollToItem(0)
    }

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        label = { Text(t("Search any city or town")) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    LazyColumn(state = list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val cities = results
        when {
            cities == null -> item { Hint(t("Searching…")) }
            cities.isEmpty() -> item {
                Hint(t("No place found. Check the spelling, or choose the nearest town. Prayer times will be almost the same."))
            }
            else -> items(cities) { city -> CityRow(city, onClick = { onChoose(city) }) }
        }
        item { Hint(t("City data: GeoNames (geonames.org), CC BY 4.0")) }
    }
}

@Composable
private fun CityRow(city: City, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(IfColors.Card)
            .clickable(onClick = onClick).padding(14.dp),
    ) {
        Text(placeName(city.name), style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
        Text(placeName(city.area), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = IfColors.Muted, modifier = Modifier.padding(vertical = 8.dp))
}

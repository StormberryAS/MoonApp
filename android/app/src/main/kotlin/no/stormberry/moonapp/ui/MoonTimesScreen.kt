package no.stormberry.moonapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import no.stormberry.labs.carousel.LabsApp
import no.stormberry.labs.carousel.LabsCarousel
import no.stormberry.labs.carousel.LabsCarouselColors
import no.stormberry.moonapp.data.PlaceDisplay
import no.stormberry.moonapp.data.PlaceStore
import no.stormberry.moonapp.ui.components.AppFooter
import no.stormberry.moonapp.ui.components.AppHero
import no.stormberry.moonapp.ui.components.drawSkyGlow
import no.stormberry.moonapp.lunar.LunarDayKind
import no.stormberry.moonapp.lunar.LunarEvent
import no.stormberry.moonapp.lunar.MoonCalc
import no.stormberry.moonapp.lunar.MoonPhase
import no.stormberry.moonapp.widget.WidgetText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The moon-times screen: what the moon is doing, where you are, on the day you pick.
 *
 * ### Everything is sampled at 12:00 UTC of the selected date
 *
 * That is what the web app does (`app.js:315`), and the two surfaces are supposed to agree.
 * The old card sampled illumination at `Instant.now()`, so the figure drifted through the day
 * and read a point below the website on roughly half of all days, and truncated with `.toInt()`
 * where the web rounds. [MoonPhase.noonUtc] is the single place that decision lives.
 *
 * ### Why the polar cases are three messages and not one
 *
 * `MoonCalc.dayKind` has existed since the port and was never called. Both "the moon is up all
 * day" and "the moon never comes up" printed the same sentence, "does not occur today", which
 * at Bergen and further north happens several days a month and tells the user the opposite of
 * what they need to know. A transit time is also suppressed on an always-down day: the old card
 * printed a peak altitude for a moon that is below the horizon for all 24 hours, contradicting
 * the two rows above it.
 */
@Composable
fun MoonTimesScreen(
    place: ChosenPlace,
    onPlaceChange: (ChosenPlace) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    // Hoisted out of CityPicker so scrolling the card off screen cannot discard half-typed
    // input. rememberSaveable so a rotation does not either.
    var query by rememberSaveable { mutableStateOf("") }
    var latText by rememberSaveable { mutableStateOf("") }
    var lonText by rememberSaveable { mutableStateOf("") }
    var nameText by rememberSaveable { mutableStateOf("") }
    // The rename dialog of a place typed as coordinates (2.0.0, W5).
    var renaming by rememberSaveable { mutableStateOf(false) }
    var renameText by rememberSaveable { mutableStateOf("") }

    val zone = remember(place.zoneId) { PlaceDay.zoneOf(place.zoneId, ZoneId.systemDefault()) }

    // The date is NOT persisted. Opening the app tomorrow should show tomorrow, not the day
    // you last happened to be curious about. Same rule as SunApp.
    // Today in the PLACE's zone, not the phone's (1.0.8): with Sydney chosen on a phone in Oslo
    // late in the evening the app opens on Sydney's date, the day the home screen widget shows.
    var date by rememberSaveable { mutableStateOf(PlaceDay.today(zone)) }

    // A place chosen from the catalogue, typed as coordinates, or renamed (2.0.0, W5).
    val choose: (ChosenPlace) -> Unit = { chosen ->
        // Showing today for the old place: show today for the new one (PlaceDay).
        date = PlaceDay.afterPlaceChange(
            date, zone, PlaceDay.zoneOf(chosen.zoneId, ZoneId.systemDefault()), Instant.now()
        )
        PlaceStore.saveLocation(
            context, chosen.label, chosen.latDeg, chosen.lonDeg, chosen.zoneId, chosen.name
        )
        // Every armed alarm is anchored to a location, so moving the location has
        // to re-arm them or they keep firing on the old one. The old code called
        // rearmAllAlarms but each stored rule kept its OWN latDeg/lonDeg, so the
        // call was a no-op for existing rules; App.kt now rewrites them.
        onPlaceChange(chosen)
    }

    val isTypedPlace = PlaceDisplay.isTypedPlace(place.label.trim())

    if (renaming) {
        AlertDialog(
            onDismissRequest = { renaming = false },
            // Opaque, as the first-run notice: Moon.Card is 75 per cent opaque (a panel over the
            // page), and as a dialog's container it let the card behind show through the buttons
            // (Round 8, M1). The scrim is the platform's dim behind a dialog, the same as there.
            containerColor = Moon.Surface,
            titleContentColor = Moon.TextPrimary,
            textContentColor = Moon.TextSecondary,
            title = { Text("Name this place") },
            text = {
                Column {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = PlaceDisplay.limitNameInput(it) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Name (optional)") },
                        placeholder = { Text("For example Home") },
                        colors = moonFieldColours(),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        renaming = false
                        // A blank name takes the name away; the coordinates stay.
                        choose(place.copy(name = PlaceDisplay.sanitiseName(renameText)))
                    },
                ) { Text("Save", color = Moon.Silver) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = false }) { Text("Cancel", color = Moon.Silver) }
            },
        )
    }
    val noon = remember(date) { MoonPhase.noonUtc(date) }
    // The place's zone, not UTC. This is the whole fix for the app disagreeing with
    // moon.stormberry.as: see the KDoc on MoonCalc.times.
    val times = remember(place.latDeg, place.lonDeg, date, zone) {
        MoonCalc.times(date, place.latDeg, place.lonDeg, zone)
    }
    val kind = remember(place.latDeg, place.lonDeg, date, zone) {
        MoonCalc.dayKind(date, place.latDeg, place.lonDeg, zone)
    }
    // A date the place's clocks skipped (Pacific/Apia, 30 December 2011) has no times to show,
    // and the polar notice would contradict the dashes beside it (fix round 2).
    val occurs = remember(date, zone) { MoonCalc.dateOccurs(date, zone) }
    val illum = remember(noon) { MoonCalc.illumination(noon) }
    val position = remember(noon, place.latDeg, place.lonDeg) {
        MoonCalc.position(noon, place.latDeg, place.lonDeg)
    }
    // In the place's zone: the first new and full moon at or after the start of this day there,
    // dated there, as the website shows them (1.0.4, fix F-1).
    val lunations = remember(date, zone) { MoonPhase.nextLunations(date, zone) }

    val dateFmt = remember { DateTimeFormatter.ofPattern("EEEE d MMMM yyyy") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .drawBehind { drawSkyGlow() },
        // No side padding on the list itself: the footer is full width, like CheckLink's, and the
        // other items take the 16 dp gutter from [gutter] instead.
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // The hero, then the app's functions, as on CheckLink. 16 dp more under the hero, on top
        // of the list's 16, makes the 32 dp CheckLink puts between its hero and its first card.
        item { AppHero(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) }

        item {
            DateBar(
                label = date.format(dateFmt),
                onPrev = { date = date.minusDays(1) },
                onNext = { date = date.plusDays(1) },
                onToday = { date = PlaceDay.today(zone) },
                isToday = date == PlaceDay.today(zone),
                modifier = gutter,
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Moon.Card),
                shape = RoundedCornerShape(16.dp),
                modifier = gutter.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        MoonPhase.name(illum.phase),
                        style = MaterialTheme.typography.titleMedium,
                        color = Moon.Silver,
                    )
                    Spacer(Modifier.height(8.dp))
                    // Math.round, matching app.js:357. The old card truncated with .toInt().
                    StatRow("Illumination", "${Math.round(illum.fraction * 100)}%")
                    StatRow("Distance", "${"%,d".format(Math.round(position.distanceKm))} km")
                    StatRow("Next new moon", lunations.nextNew?.format(dateFmt) ?: "Not found")
                    StatRow("Next full moon", lunations.nextFull?.format(dateFmt) ?: "Not found")

                    Spacer(Modifier.height(12.dp))
                    // A place typed as coordinates shows its name, whole, or "Your coordinates"
                    // when it has none, with the coordinates under it (2.0.0, W5).
                    Text(
                        PlaceDisplay.appPlaceName(place.label, place.name),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Moon.TextPrimary,
                    )
                    Text(
                        MoonPhase.formatCoordinates(place.latDeg, place.lonDeg),
                        style = MaterialTheme.typography.bodySmall,
                        color = Moon.TextSecondary,
                    )
                    if (isTypedPlace) {
                        TextButton(onClick = { renameText = place.name; renaming = true }) {
                            Text(if (place.name.isEmpty()) "Add a name" else "Rename", color = Moon.Silver)
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Moon.Card),
                shape = RoundedCornerShape(16.dp),
                modifier = gutter.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    if (!occurs) {
                        PolarNotice(
                            "This date did not happen here",
                            "The clocks in ${zone.id} skipped it. Please select another date.",
                            Moon.Silver,
                        )
                    } else {
                        when (kind) {
                            LunarDayKind.ALWAYS_UP -> PolarNotice(
                                "The moon is above the horizon all day",
                                "It neither rises nor sets on this date at this latitude.",
                                Moon.Silver,
                            )
                            LunarDayKind.ALWAYS_DOWN -> PolarNotice(
                                "The moon stays below the horizon all day",
                                "It neither rises nor sets on this date at this latitude.",
                                Moon.NewMoon,
                            )
                            LunarDayKind.NORMAL -> Unit
                        }

                        if (kind != LunarDayKind.NORMAL) Spacer(Modifier.height(12.dp))

                        fun show(i: Instant?): String = cardTime(i, zone)

                        TimeRow("Moonrise", show(times[LunarEvent.MOONRISE]), Moon.Blue)
                        // Suppressed when the moon is below the horizon for the whole day: a peak
                        // altitude for a moon that never comes up contradicts the rows around it.
                        if (kind != LunarDayKind.ALWAYS_DOWN) {
                            TimeRow("Transit", show(times[LunarEvent.LUNAR_TRANSIT]), Moon.Violet)
                        }
                        TimeRow("Moonset", show(times[LunarEvent.MOONSET]), Moon.Teal)

                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Times shown in ${zone.id}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Moon.TextMuted,
                        )
                    }
                }
            }
        }

        item {
            CityPicker(
                modifier = gutter,
                query = query,
                onQueryChange = { query = it },
                latText = latText,
                onLatTextChange = { latText = it },
                lonText = lonText,
                onLonTextChange = { lonText = it },
                nameText = nameText,
                onNameTextChange = { nameText = it },
                onPlaceChosen = choose,
            )
        }

        // The website's "Explore the Stormberry Ecosystem" carousel, above the footer as there
        // (1.0.8). Every card opens its website through ACTION_VIEW: no INTERNET permission.
        item {
            Spacer(Modifier.height(16.dp))
            LabsCarousel(current = LabsApp.MOON_APP, colors = CarouselColors)
        }

        // CheckLink's footer, edge to edge. The list's 16 dp spacing above it, and the 16 dp
        // here, make the 32 dp CheckLink leaves between its last card and its footer.
        item {
            Spacer(Modifier.height(16.dp))
            AppFooter()
        }
    }
}

/**
 * A time on the card: "18:42" in the place's zone, or an en dash (U+2013) when the event does not
 * happen that day, the same text as on the home screen widgets (1.0.8; the card printed an em
 * dash before, against the house style).
 */
internal fun cardTime(i: Instant?, zone: ZoneId): String = WidgetText.time(i, zone)

/**
 * The colours of moon.stormberry.as's carousel (`style.css`): `--text-secondary` heading,
 * `--bg-card` cards with a `--border` edge (white at 7 per cent, as [Moon.Border]), and the
 * `--accent-teal` border on the app's own card.
 */
private val CarouselColors = LabsCarouselColors(
    title = Moon.TextSecondary,
    label = Moon.TextPrimary,
    cardFill = Moon.Card,
    cardBorder = Moon.Border,
    accent = Moon.Teal,
    rule = Moon.Border,
    checkmark = Moon.Background,
)

/** The 16 dp side gutter of every item except the full-width footer. */
private val gutter = Modifier.padding(horizontal = 16.dp)

@Composable
private fun DateBar(
    label: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    isToday: Boolean,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Moon.Card),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onPrev) { Text("‹", color = Moon.Silver) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Moon.TextPrimary,
                )
                if (!isToday) {
                    TextButton(onClick = onToday) {
                        Text("Back to today", color = Moon.TextSecondary)
                    }
                }
            }
            TextButton(onClick = onNext) { Text("›", color = Moon.Silver) }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // A gap the value can never close, and a value that wraps flush right. Set in Inter,
        // "Next new moon" plus a long date ("Wednesday 9 December 2026") is wider than a
        // 360 dp phone allows: the two ran together and the year wrapped under the left edge.
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = Moon.TextSecondary,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = Moon.TextPrimary,
            textAlign = TextAlign.End,
        )
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun TimeRow(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = accent)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Moon.TextPrimary)
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun PolarNotice(title: String, body: String, accent: Color) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = accent)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = Moon.TextSecondary)
    }
}

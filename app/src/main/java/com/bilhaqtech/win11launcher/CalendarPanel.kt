package com.bilhaqtech.win11launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** One square of the month grid. [inMonth] is false for the greyed days of the months around it. */
data class CalendarDay(val year: Int, val month: Int, val day: Int, val inMonth: Boolean)

object MonthGrid {
    /** Six weeks starting on [firstDayOfWeek] (Calendar.SUNDAY / MONDAY …), as Windows shows them. */
    fun days(year: Int, month: Int, firstDayOfWeek: Int): List<CalendarDay> {
        val c = Calendar.getInstance().apply {
            clear()
            set(year, month, 1)
        }
        val back = (c.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
        c.add(Calendar.DAY_OF_MONTH, -back)
        return List(42) {
            CalendarDay(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) == month)
                .also { c.add(Calendar.DAY_OF_MONTH, 1) }
        }
    }

    /** Short weekday names in grid order, e.g. Su Mo Tu … */
    fun weekdays(locale: Locale, firstDayOfWeek: Int): List<String> {
        val names = DateFormatSymbols.getInstance(locale).shortWeekdays // index 1 = Sunday
        return List(7) { i -> names[(firstDayOfWeek - 1 + i) % 7 + 1].take(2) }
    }
}

private val Panel get() = Color(0xC4202A3F).tone
private val Accent @Composable get() = Appearance.accent
private val Muted get() = Color(0xFF9AA8C0).tone

/** The calendar under the notification center: full date on top, a month you can page through. */
@Composable
fun CalendarPanel(modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    val locale = if (strings === IndonesianStrings) Locale.forLanguageTag("id") else Locale.ENGLISH
    val today = remember { Calendar.getInstance() }
    val firstDay = remember(locale) { Calendar.getInstance(locale).firstDayOfWeek }
    // Months counted from today's month, so paging is simple arithmetic
    var shift by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(true) }
    var picked by remember { mutableStateOf<CalendarDay?>(null) }
    val shown = (today.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, shift) }
    val year = shown.get(Calendar.YEAR)
    val month = shown.get(Calendar.MONTH)

    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .acrylic(Panel)
            .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(10.dp))
            .testTag("calendar_panel")
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                SimpleDateFormat("EEEE, d MMMM", locale).format(today.time),
                color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
            )
            Icon(if (expanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowUp, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        if (!expanded) return@Column
        HorizontalDivider(color = Color(0x1FFFFFFF))
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    SimpleDateFormat("MMMM yyyy", locale).format(shown.time),
                    color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(4.dp)).clickable { shift = 0 }.padding(4.dp).testTag("calendar_month"),
                )
                ArrowButton(Icons.Outlined.KeyboardArrowUp, "calendar_prev") { shift-- }
                ArrowButton(Icons.Outlined.KeyboardArrowDown, "calendar_next") { shift++ }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                MonthGrid.weekdays(locale, firstDay).forEach { name ->
                    Text(name, color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f).padding(vertical = 4.dp), textAlign = TextAlign.Center)
                }
            }
            MonthGrid.days(year, month, firstDay).chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { d ->
                        val isToday = d.year == today.get(Calendar.YEAR) && d.month == today.get(Calendar.MONTH) && d.day == today.get(Calendar.DAY_OF_MONTH)
                        val isPicked = d == picked
                        Box(
                            Modifier.weight(1f).aspectRatio(1.15f).padding(2.dp).clip(CircleShape)
                                .background(if (isToday) Accent else Color.Transparent)
                                .border(1.dp, if (isPicked && !isToday) Accent else Color.Transparent, CircleShape)
                                .clickable {
                                    picked = d
                                    if (!d.inMonth) shift += if (d.month == (month + 1) % 12) 1 else -1
                                }
                                .testTag(if (isToday) "calendar_today" else "calendar_day"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                d.day.toString(),
                                color = when {
                                    isToday -> Color(0xFF0B1220).tone
                                    d.inMonth -> Color.White
                                    else -> Color(0x66FFFFFF)
                                },
                                fontSize = 12.sp,
                                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArrowButton(icon: ImageVector, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.size(28.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
}

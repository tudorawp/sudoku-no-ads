package com.sudokunoads.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudokunoads.app.engine.StrategiesCatalog
import com.sudokunoads.app.model.FavoritePuzzle
import com.sudokunoads.app.model.StrategyLesson
import com.sudokunoads.app.model.StrategyTier
import com.sudokunoads.app.ui.components.SoftCard
import com.sudokunoads.app.ui.components.StrategyMiniBoard
import com.sudokunoads.app.ui.components.TopBackBar
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.theme.AccentAmber
import com.sudokunoads.app.ui.theme.SerifFont
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BasicRulesScreen(onBack: () -> Unit) {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        TopBackBar(title = strings.basicRules, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RuleCard(
                number = "1",
                title = if (strings.isRo) "Completează fiecare rând" else "Fill every row",
                body = if (strings.isRo)
                    "Într-un Sudoku 9×9, fiecare rând trebuie să conțină cifrele de la 1 la 9 fără repetări. În modul 16×16 se folosesc simbolurile 1–9 și A–G."
                else
                    "In classic 9×9 Sudoku, every horizontal row must contain digits 1 through 9 with no repeats. In 16×16 mode, use symbols 1–9 and A–G."
            )
            RuleCard(
                number = "2",
                title = if (strings.isRo) "Completează fiecare coloană" else "Fill every column",
                body = if (strings.isRo)
                    "Fiecare coloană verticală trebuie să conțină de asemenea toate cifrele de la 1 la 9 (sau 1–9 și A–G în 16×16) o singură dată."
                else
                    "Every vertical column must also contain all digits 1 through 9 (or 1–9 and A–G in 16×16) exactly once."
            )
            RuleCard(
                number = "3",
                title = if (strings.isRo) "Completează fiecare bloc" else "Fill every box",
                body = if (strings.isRo)
                    "Tabla este împărțită în blocuri de 3×3 (sau 4×4 în 16×16). Fiecare bloc trebuie să conțină fiecare simbol exact o singură dată."
                else
                    "The grid is divided into 3×3 boxes (or 4×4 boxes in 16×16). Every box must hold each symbol exactly once."
            )
            RuleCard(
                number = "4",
                title = if (strings.isRo) "Folosește note & Arrows GO!" else "Notes & Arrows GO!",
                body = if (strings.isRo)
                    "Apasă Creion (sau Fast Pencil pentru toți candidații instant) pentru a-ți nota variantele. În Arrows GO!, apasă săgețile cu drumul liber spre margine pentru a le scoate din labirint."
                else
                    "Toggle Pencil (or Fast Pencil to fill every valid candidate at once) for notes. In Arrows GO!, tap arrows whose forward path to the edge is completely unobstructed."
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun RuleCard(number: String, title: String, body: String) {
    SoftCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, elevation = 3.dp) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = number,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.height(4.dp))
                Text(
                    body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Complete Strategies screen matching Screenshots 08, 09, 10 (all 17 strategies!) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StrategiesScreen(onBack: () -> Unit) {
    val strings = LocalStrings.current
    var activeLesson by remember { mutableStateOf<StrategyLesson?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        TopBackBar(title = strings.strategies, onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StrategyTier.entries.forEach { tier ->
                val tierLessons = remember(tier) { StrategiesCatalog.lessons.filter { it.tier == tier } }
                Text(
                    text = strings.tierName(tier),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp, start = 4.dp, bottom = 2.dp)
                )
                tierLessons.forEach { lesson ->
                    SoftCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        elevation = 3.dp,
                        onClick = { activeLesson = lesson }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (strings.isRo) lesson.titleRo else lesson.titleEn,
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { activeLesson = lesson }
                            ) {
                                Text(
                                    text = strings.learn,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Interactive Strategy Learn Sheet
    if (activeLesson != null) {
        val lesson = activeLesson!!
        ModalBottomSheet(
            onDismissRequest = { activeLesson = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (strings.isRo) lesson.titleRo else lesson.titleEn,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StrategyMiniBoard(
                    lesson = lesson,
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .padding(vertical = 4.dp)
                )
                Text(
                    text = if (strings.isRo) lesson.summaryRo else lesson.summaryEn,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFont, fontSize = 15.sp, lineHeight = 22.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (strings.isRo) lesson.tipRo else lesson.tipEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Button(
                    onClick = { activeLesson = null },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(strings.gotIt, color = Color.White)
                }
            }
        }
    }
}

@Composable
fun FavoritesScreen(
    favorites: List<FavoritePuzzle>,
    onBack: () -> Unit,
    onPlayFavorite: (FavoritePuzzle) -> Unit,
    onRemoveFavorite: (String) -> Unit
) {
    val strings = LocalStrings.current
    val fmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        TopBackBar(title = strings.favorites, onBack = onBack)

        if (favorites.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.StarOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = strings.noFavorites,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                favorites.forEach { fav ->
                    SoftCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        onClick = { onPlayFavorite(fav) }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${fav.difficulty.emoji} ${strings.difficultyName(fav.difficulty)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = fmt.format(Date(fav.savedAtMs)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onRemoveFavorite(fav.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HelpCenterScreen(onBack: () -> Unit) {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        TopBackBar(title = strings.helpCenter, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RuleCard(
                "⚡",
                if (strings.isRo) "Mod Fulger & Cifra prima" else "Lightning & Number First",
                if (strings.isRo)
                    "Apasă lung o cifră de pe tastatură pentru a o bloca și a o plasa rapid în mai multe celule. Comutatorul cu fulger activează modul rapid direct de sub tablă."
                else
                    "Long-press any digit on the keypad to lock it and fill multiple cells rapidly. Toggle the bolt switch beneath the board anytime."
            )
            RuleCard(
                "∞",
                if (strings.isRo) "Fast Pencil & Indiciu inteligent" else "Fast Pencil & Smart Hint",
                if (strings.isRo)
                    "Fast Pencil completează instant toți candidații valizi pentru toate celulele goale. Smart Hint explică logic următoarea mutare — ambele sunt mereu gratuite și nelimitate."
                else
                    "Fast Pencil fills all valid candidate notes in one tap. Smart Hint explains the next logical step visually — both are always free and unlimited."
            )
            RuleCard(
                "→",
                if (strings.isRo) "Arrows GO!" else "Arrows GO!",
                if (strings.isRo)
                    "Fiecare săgeată poate ieși de pe tablă doar dacă nicio altă săgeată nu îi blochează traseul drept înainte. Fiecare nivel generat este garantat rezolvabil matematic."
                else
                    "Each arrow exits the board only when no other remaining arrow blocks its straight forward ray. Every generated level is mathematically guaranteed solvable."
            )
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        TopBackBar(title = strings.about, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.GridOn,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(46.dp)
                    )
                }
            }
            Text(
                text = "Sudoku & Arrows GO!",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "v1.0.0",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SoftCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.offlineBadge,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.zeroAdsDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

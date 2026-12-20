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
import com.sudokunoads.app.model.StrategyLegendMode
import com.sudokunoads.app.model.StrategyLesson
import com.sudokunoads.app.model.StrategyTier
import com.sudokunoads.app.ui.components.SoftCard
import com.sudokunoads.app.ui.components.StrategyMiniBoard
import com.sudokunoads.app.ui.components.TopBackBar
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.theme.AccentAmber
import com.sudokunoads.app.ui.theme.BrandBlue
import com.sudokunoads.app.ui.theme.SansFont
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

/** Complete Strategies screen matching Screenshots 08, 09, 10 (all 17 strategies with Learn + Practice!) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StrategiesScreen(
    practiceCounts: Map<String, Int>,
    onBack: () -> Unit,
    onPracticeStrategy: (String) -> Unit
) {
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
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = if (strings.isRo) lesson.titleRo else lesson.titleEn,
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val doneCount = practiceCounts[lesson.id] ?: 0
                                if (doneCount > 0) {
                                    Text(
                                        text = "✓ $doneCount",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color(0xFF15803D)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onPracticeStrategy(lesson.id) }
                                ) {
                                    Text(
                                        text = strings.practiceBtn,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Interactive Step-by-Step Strategy Learn Sheet
    if (activeLesson != null) {
        val lesson = activeLesson!!
        var stepIndex by remember(lesson.id) { mutableIntStateOf(if (lesson.steps.isNotEmpty()) lesson.steps.lastIndex else 0) }
        val activeStep = lesson.steps.getOrNull(stepIndex)
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { activeLesson = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header: Tier pill + Strategy title
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = strings.tierName(lesson.tier),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = if (strings.isRo) lesson.titleRo else lesson.titleEn,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Large, crystal-clear interactive 9x9 board with R1..R9 / C1..C9 axes & vector connectors
                StrategyMiniBoard(
                    lesson = lesson,
                    step = activeStep,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 390.dp)
                )

                // Compact color legend pills matching active strategy mode
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    when (lesson.legendMode) {
                        StrategyLegendMode.PLACEMENT -> {
                            LegendPill(Color(0xFF1D5EE0), strings.legendScan)
                            LegendPill(Color(0xFF15803D), strings.legendTarget)
                        }
                        StrategyLegendMode.SUBSET -> {
                            LegendPill(Color(0xFF1D5EE0), strings.legendPattern)
                            LegendPill(Color(0xFFDC2626), strings.legendEliminate)
                        }
                        StrategyLegendMode.WING -> {
                            LegendPill(Color(0xFF7C3AED), strings.legendPivot)
                            LegendPill(Color(0xFFD97706), strings.legendWing)
                            LegendPill(Color(0xFFDC2626), strings.legendEliminate)
                        }
                        StrategyLegendMode.FISH -> {
                            LegendPill(Color(0xFF1D5EE0), strings.legendPattern)
                            LegendPill(Color(0xFF0F766E), strings.legendScan)
                            LegendPill(Color(0xFFDC2626), strings.legendEliminate)
                        }
                    }
                }

                // Interactive step tabs + step explanation card
                if (lesson.steps.isNotEmpty() && activeStep != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        lesson.steps.forEachIndexed { i, _ ->
                            val selected = stepIndex == i
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { stepIndex = i },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "${strings.stepPrefix} ${i + 1}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(vertical = 8.dp)
                                        .fillMaxWidth(),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }

                    // Active step description card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (strings.isRo) activeStep.titleRo else activeStep.titleEn,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                ),
                                color = BrandBlue
                            )
                            Text(
                                text = if (strings.isRo) activeStep.bodyRo else activeStep.bodyEn,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = SansFont,
                                    fontSize = 14.5.sp,
                                    lineHeight = 21.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TextButton(
                                    onClick = { if (stepIndex > 0) stepIndex-- },
                                    enabled = stepIndex > 0
                                ) {
                                    Text("← ${strings.prevBtn}")
                                }
                                TextButton(
                                    onClick = { if (stepIndex < lesson.steps.lastIndex) stepIndex++ },
                                    enabled = stepIndex < lesson.steps.lastIndex
                                ) {
                                    Text("${strings.nextBtn} →")
                                }
                            }
                        }
                    }
                }

                // Crystal-clear "Why this works" proof card!
                val whyText = if (strings.isRo) lesson.whyItWorksRo else lesson.whyItWorksEn
                if (whyText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFECFDF3),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Psychology,
                                    contentDescription = null,
                                    tint = Color(0xFF15803D),
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = strings.whyItWorksTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    ),
                                    color = Color(0xFF15803D)
                                )
                            }
                            Text(
                                text = whyText,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = SansFont,
                                    fontSize = 14.sp,
                                    lineHeight = 20.5.sp
                                ),
                                color = Color(0xFF14532D)
                            )
                        }
                    }
                }

                // Quick tip pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp).padding(top = 1.dp)
                        )
                        Column {
                            Text(
                                text = strings.quickTipTitle,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (strings.isRo) lesson.tipRo else lesson.tipEn,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val id = lesson.id
                        activeLesson = null
                        onPracticeStrategy(id)
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.SportsEsports, contentDescription = null, modifier = Modifier.size(19.dp), tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.practiceThisBtn, color = Color.White)
                }
                TextButton(
                    onClick = { activeLesson = null },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.gotIt)
                }
            }
        }
    }
}

@Composable
private fun LegendPill(color: Color, label: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(color, RoundedCornerShape(50))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = color
            )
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

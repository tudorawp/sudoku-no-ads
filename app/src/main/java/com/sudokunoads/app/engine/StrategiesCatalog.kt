package com.sudokunoads.app.engine

import com.sudokunoads.app.model.StrategyLegendMode
import com.sudokunoads.app.model.StrategyLesson
import com.sudokunoads.app.model.StrategyStep
import com.sudokunoads.app.model.StrategyTier

/**
 * Complete catalog of all 17 Sudoku strategies across Beginner (5), Intermediate (7),
 * and Advanced (5) tiers, each with:
 * - Mathematically verified 9x9 examples (with R1..R9 / C1..C9 coordinates)
 * - 3-step interactive visual walkthroughs (highlight bands, connector lines, emphasized digits)
 * - Explicit "Why this works" proof explanations in English and Romanian
 */
object StrategiesCatalog {

    private fun emptyBoard(): MutableList<Int> = MutableList(81) { 0 }

    private fun boardWith(vararg entries: Pair<Int, Int>): List<Int> {
        val b = emptyBoard()
        for ((idx, v) in entries) b[idx] = v
        return b
    }

    private fun rowSet(r: Int): Set<Int> = (0 until 9).map { r * 9 + it }.toSet()
    private fun colSet(c: Int): Set<Int> = (0 until 9).map { it * 9 + c }.toSet()
    private fun boxSet(bx: Int): Set<Int> {
        val br = (bx / 3) * 3
        val bc = (bx % 3) * 3
        return buildSet {
            for (dr in 0 until 3) for (dc in 0 until 3) add((br + dr) * 9 + (bc + dc))
        }
    }

    val lessons: List<StrategyLesson> = listOf(
        // ==================== BEGINNER (5) ====================
        StrategyLesson(
            id = "last_free_cell",
            tier = StrategyTier.BEGINNER,
            legendMode = StrategyLegendMode.PLACEMENT,
            titleEn = "Last Free Cell",
            titleRo = "Ultima celulă liberă",
            summaryEn = "When a row, column, or 3×3 box already has 8 digits filled, only one symbol from 1–9 is missing — it goes in the last empty cell.",
            summaryRo = "Când un rând, o coloană sau un bloc 3×3 are deja 8 cifre completate, lipsește o singură cifră din 1–9 — ea merge în ultima celulă liberă.",
            whyItWorksEn = "Every unit must contain each digit 1–9 exactly once. Counting the 8 placed digits {1, 2, 3, 4, 6, 7, 8, 9} leaves only 5.",
            whyItWorksRo = "Fiecare grup trebuie să conțină cifrele 1–9 exact o dată.\n• Pe rândul R4 apar deja: 1, 2, 3, 4, 6, 7, 8, 9.\n• Singura cifră rămasă este 5.",
            tipEn = "Always scan rows, columns, and boxes that look nearly full first.",
            tipRo = "Caută mai întâi rândurile, coloanele și blocurile aproape pline.",
            board = boardWith(
                27 to 4, 28 to 1, 29 to 7, 30 to 9, 31 to 2, 32 to 8, 34 to 6, 35 to 3
            ),
            peerCells = rowSet(3),
            focusCells = setOf(33),
            targetCell = 33,
            targetValue = 5,
            steps = listOf(
                StrategyStep(
                    titleEn = "Spot a nearly full unit",
                    titleRo = "Găsește un grup aproape plin",
                    bodyEn = "Row R4 already has 8 filled cells. Only cell R4C7 is empty.",
                    bodyRo = "Rândul R4 are deja 8 celule completate. Doar celula R4C7 este liberă.",
                    highlightRows = setOf(3),
                    primaryCells = setOf(33)
                ),
                StrategyStep(
                    titleEn = "Check the missing digit",
                    titleRo = "Identifică cifra lipsă",
                    bodyEn = "Count 1 to 9 on R4: 1, 2, 3, 4, [?], 6, 7, 8, 9. The missing digit is 5.",
                    bodyRo = "Numără de la 1 la 9 pe R4: 1, 2, 3, 4, [?], 6, 7, 8, 9. Lipsește doar 5.",
                    highlightRows = setOf(3),
                    primaryCells = setOf(33)
                ),
                StrategyStep(
                    titleEn = "Place the forced digit",
                    titleRo = "Plasează cifra forțată",
                    bodyEn = "Write 5 directly in R4C7.",
                    bodyRo = "Completează direct 5 în R4C7.",
                    highlightRows = setOf(3),
                    showTargetPlacement = true
                )
            )
        ),

        StrategyLesson(
            id = "last_possible_number",
            tier = StrategyTier.BEGINNER,
            legendMode = StrategyLegendMode.PLACEMENT,
            titleEn = "Last Possible Number",
            titleRo = "Ultimul număr posibil",
            summaryEn = "Check every digit seen by one empty cell across its row, column, and 3×3 box. If 8 different digits are already taken, only the 9th can fit.",
            summaryRo = "Privește toate cifrele văzute de o celulă goală pe rând, coloană și bloc. Dacă apar deja 8 cifre distincte, doar a 9-a mai încape.",
            whyItWorksEn = "R5C5 cannot repeat any digit from R5 (1,2,3,4), C5 (5,6,7), or Box 5 (8). The only remaining option is 9.",
            whyItWorksRo = "• Pe rândul R5 sunt blocate: 1, 2, 3, 4.\n• Pe coloana C5 sunt blocate: 5, 6, 7.\n• În blocul central este blocat: 8.\n• Singura cifră posibilă în R5C5 rămâne 9.",
            tipEn = "Focus on empty cells where the crossing row, column, and box are busy.",
            tipRo = "Concentreză-te pe celulele la intersecția unor rânduri și coloane aglomerate.",
            board = boardWith(
                36 to 1, 37 to 2, 38 to 3, 41 to 4,
                4 to 5, 13 to 6, 67 to 7,
                49 to 8
            ),
            peerCells = rowSet(4) + colSet(4) + boxSet(4),
            focusCells = setOf(40),
            targetCell = 40,
            targetValue = 9,
            steps = listOf(
                StrategyStep(
                    titleEn = "Pick an empty intersection",
                    titleRo = "Alege o celulă de intersecție",
                    bodyEn = "Look at center cell R5C5 and scan its row R5, column C5, and center box.",
                    bodyRo = "Privește celula centrală R5C5 și scanează rândul R5, coloana C5 și blocul central.",
                    highlightRows = setOf(4),
                    highlightCols = setOf(4),
                    highlightBoxes = setOf(4),
                    primaryCells = setOf(40)
                ),
                StrategyStep(
                    titleEn = "Cross out seen digits",
                    titleRo = "Elimină cifrele văzute",
                    bodyEn = "Digits 1–4 block row R5, 5–7 block column C5, and 8 blocks the center box.",
                    bodyRo = "Cifrele 1–4 sunt pe R5, 5–7 pe C5, iar 8 în blocul central. Doar 9 lipsește.",
                    highlightRows = setOf(4),
                    highlightCols = setOf(4),
                    highlightBoxes = setOf(4),
                    primaryCells = setOf(40),
                    secondaryCells = setOf(36, 37, 38, 41, 4, 13, 67, 49)
                ),
                StrategyStep(
                    titleEn = "Place 9 in R5C5",
                    titleRo = "Plasează 9 în R5C5",
                    bodyEn = "Because 9 is the only allowed digit, place it in R5C5.",
                    bodyRo = "Fiind singura cifră permisă, plasează 9 în R5C5.",
                    highlightBoxes = setOf(4),
                    showTargetPlacement = true
                )
            )
        ),

        StrategyLesson(
            id = "cross_hatching",
            tier = StrategyTier.BEGINNER,
            legendMode = StrategyLegendMode.PLACEMENT,
            focusDigit = 7,
            titleEn = "Cross Hatching",
            titleRo = "Încrucișare (Cross Hatching)",
            summaryEn = "Pick one digit (here 7) and project straight lines from where it already sits along rows and columns until only one legal cell remains inside a 3×3 box.",
            summaryRo = "Alege o cifră (aici 7) și trasează linii imaginare pe rândurile și coloanele unde există deja, până rămâne un singur loc liber într-un bloc 3×3.",
            whyItWorksEn = "• R4C1=7 blocks all of Row R4.\n• R6C9=7 blocks all of Row R6.\n• R1C5=7 blocks all of Column C5.\n• R8C6=7 blocks all of Column C6.\n• Inside the center box, ONLY R5C4 survives!",
            whyItWorksRo = "• 7 din R4C1 blochează tot rândul R4.\n• 7 din R6C9 blochează tot rândul R6.\n• 7 din R1C5 blochează toată coloana C5.\n• 7 din R8C6 blochează toată coloana C6.\n• În blocul central rămâne liberă DOAR celula R5C4!",
            tipEn = "Scan digits 1 through 9 one by one — it builds fast solving momentum.",
            tipRo = "Parcurge cifrele 1–9 pe rând pentru a găsi rapid plasări sigure.",
            board = boardWith(27 to 7, 53 to 7, 4 to 7, 68 to 7),
            peerCells = rowSet(3) + rowSet(5) + colSet(4) + colSet(5) + boxSet(4),
            focusCells = setOf(27, 53, 4, 68),
            targetCell = 39,
            targetValue = 7,
            steps = listOf(
                StrategyStep(
                    titleEn = "Locate existing 7s",
                    titleRo = "Localizează cifrele 7 existente",
                    bodyEn = "Find the 7s pointing at the center box: R4C1, R6C9, R1C5, and R8C6.",
                    bodyRo = "Găsește cifrele 7 orientate spre blocul central: R4C1, R6C9, R1C5 și R8C6.",
                    highlightBoxes = setOf(4),
                    secondaryCells = setOf(27, 53, 4, 68),
                    primaryCells = setOf(39)
                ),
                StrategyStep(
                    titleEn = "Project row & column lines",
                    titleRo = "Trasează liniile de blocaj",
                    bodyEn = "Rows R4 and R6 plus columns C5 and C6 cross out 8 of the 9 cells in Box 5!",
                    bodyRo = "Rândurile R4, R6 și coloanele C5, C6 taie 8 din cele 9 celule ale blocului central!",
                    highlightBoxes = setOf(4),
                    highlightRows = setOf(3, 5),
                    highlightCols = setOf(4, 5),
                    secondaryCells = setOf(27, 53, 4, 68),
                    primaryCells = setOf(39)
                ),
                StrategyStep(
                    titleEn = "Place 7 in R5C4",
                    titleRo = "Plasează 7 în R5C4",
                    bodyEn = "R5C4 is the sole unblocked cell in Box 5, so place 7 there.",
                    bodyRo = "R5C4 este singura celulă neblocată din blocul central — pune 7 acolo.",
                    highlightBoxes = setOf(4),
                    showTargetPlacement = true
                )
            )
        ),

        StrategyLesson(
            id = "naked_single",
            tier = StrategyTier.BEGINNER,
            legendMode = StrategyLegendMode.PLACEMENT,
            focusDigit = 7,
            titleEn = "Naked Single",
            titleRo = "Candidat unic",
            summaryEn = "When pencil notes are filled in, any empty cell with just a single remaining candidate must hold that digit.",
            summaryRo = "Când notele (creionul) sunt completate, orice celulă goală care mai are un singur candidat trebuie să primească acea cifră.",
            whyItWorksEn = "All other 8 digits are already ruled out by the row, column, or box, so the cell has literally one legal value left.",
            whyItWorksRo = "• În R2C3 au fost eliminate toate cifrele în afară de 7.\n• Deoarece o celulă trebuie să conțină o cifră validă, singura alegere este 7.",
            tipEn = "Tap Fast Pencil to reveal Naked Singles across the whole grid instantly.",
            tipRo = "Folosește Fast Pencil pentru a vedea instant toți candidații unici.",
            board = boardWith(
                0 to 2, 1 to 5, 2 to 8, 9 to 6, 10 to 9, 18 to 1, 20 to 4, 15 to 3
            ),
            peerCells = boxSet(0) + rowSet(1),
            notes = mapOf(
                11 to listOf(7),
                19 to listOf(3, 7)
            ),
            focusCells = setOf(11),
            targetCell = 11,
            targetValue = 7,
            steps = listOf(
                StrategyStep(
                    titleEn = "Scan cells with notes",
                    titleRo = "Caută celule cu o singură notă",
                    bodyEn = "Look at Box 1: R3C2 still has {3, 7}, while R2C3 has only {7}.",
                    bodyRo = "Privește blocul 1: R3C2 are {3, 7}, dar R2C3 mai are doar {7}.",
                    highlightBoxes = setOf(0),
                    primaryCells = setOf(11),
                    secondaryCells = setOf(19)
                ),
                StrategyStep(
                    titleEn = "Confirm why 3 is excluded",
                    titleRo = "Verifică de ce lipsesc celelalte cifre",
                    bodyEn = "Row R2 already contains 3 (in R2C7), and Box 1 already holds 1,2,4,5,6,8,9.",
                    bodyRo = "Rândul R2 conține deja 3 (în R2C7), iar blocul 1 are 1,2,4,5,6,8,9.",
                    highlightBoxes = setOf(0),
                    highlightRows = setOf(1),
                    primaryCells = setOf(11),
                    secondaryCells = setOf(15)
                ),
                StrategyStep(
                    titleEn = "Place 7",
                    titleRo = "Plasează 7",
                    bodyEn = "Put 7 in R2C3 (and erase 7 from R3C2 automatically!).",
                    bodyRo = "Pune 7 în R2C3 (și nota 7 din R3C2 dispare automat!).",
                    highlightBoxes = setOf(0),
                    showTargetPlacement = true
                )
            )
        ),

        StrategyLesson(
            id = "hidden_single",
            tier = StrategyTier.BEGINNER,
            legendMode = StrategyLegendMode.PLACEMENT,
            focusDigit = 6,
            titleEn = "Hidden Single",
            titleRo = "Ascuns unic",
            summaryEn = "Even inside a cell with multiple notes, if one digit appears nowhere else in its row, column, or box, that digit is forced there.",
            summaryRo = "Chiar dacă o celulă are mai multe note, dacă o cifră NU mai apare nicăieri altundeva în bloc, rând sau coloană, atunci merge sigur acolo.",
            whyItWorksEn = "Digit 6 must appear somewhere in Box 1. Checking every empty cell in Box 1 shows 6 is only listed in R2C3.",
            whyItWorksRo = "• Blocul 1 trebuie să conțină cifra 6 o dată.\n• R2C2, R3C2 și R3C3 NU conțin candidatul 6.\n• Doar R2C3 mai are 6 → deci R2C3 = 6.",
            tipEn = "Sometimes a digit hides inside a crowded cell — count where each digit appears per unit.",
            tipRo = "Câteodată cifra se ascunde printre alți candidați — numără aparițiile fiecărei cifre în grup.",
            board = boardWith(
                0 to 5, 1 to 2, 2 to 9, 9 to 1, 18 to 8
            ),
            peerCells = boxSet(0),
            notes = mapOf(
                10 to listOf(3, 4, 7),
                11 to listOf(4, 6, 7),
                19 to listOf(3, 4),
                20 to listOf(3, 4, 7)
            ),
            focusCells = setOf(11),
            targetCell = 11,
            targetValue = 6,
            steps = listOf(
                StrategyStep(
                    titleEn = "Inspect candidates for 6",
                    titleRo = "Caută candidatul 6 în bloc",
                    bodyEn = "Look at all 4 empty cells in Box 1: R2C2, R2C3, R3C2, R3C3.",
                    bodyRo = "Privește cele 4 celule goale din blocul 1: R2C2, R2C3, R3C2, R3C3.",
                    highlightBoxes = setOf(0),
                    secondaryCells = setOf(10, 19, 20),
                    primaryCells = setOf(11),
                    emphasizeDigit = 6
                ),
                StrategyStep(
                    titleEn = "Only one cell can hold 6",
                    titleRo = "Doar o celulă acceptă 6",
                    bodyEn = "R2C2 has {3,4,7}, R3C2 has {3,4}, R3C3 has {3,4,7}. Only R2C3 contains 6!",
                    bodyRo = "R2C2 are {3,4,7}, R3C2 are {3,4}, R3C3 are {3,4,7}. Doar R2C3 îl conține pe 6!",
                    highlightBoxes = setOf(0),
                    primaryCells = setOf(11),
                    emphasizeDigit = 6
                ),
                StrategyStep(
                    titleEn = "Place 6 in R2C3",
                    titleRo = "Plasează 6 în R2C3",
                    bodyEn = "Ignore {4, 7} in R2C3 — 6 must live there.",
                    bodyRo = "Ignoră {4, 7} din R2C3 — 6 este forțat aici.",
                    highlightBoxes = setOf(0),
                    showTargetPlacement = true
                )
            )
        ),

        // ==================== INTERMEDIATE (7) ====================
        StrategyLesson(
            id = "naked_pair",
            tier = StrategyTier.INTERMEDIATE,
            legendMode = StrategyLegendMode.SUBSET,
            titleEn = "Naked Pair",
            titleRo = "Pereche liberă (Naked Pair)",
            summaryEn = "Two cells in the same row, column, or box sharing the exact same two candidates {2, 8} lock those digits together, clearing 2 and 8 from all other cells in that unit.",
            summaryRo = "Două celule din același rând, coloană sau bloc cu exact aceiași 2 candidați {2, 8} blochează aceste cifre, permițând eliminarea lor din restul grupului.",
            whyItWorksEn = "Between R3C3 and R3C6, one MUST be 2 and the other MUST be 8. So no other cell in Row R3 can be 2 or 8.",
            whyItWorksRo = "• Dacă R3C3 = 2 ⇒ atunci R3C6 = 8.\n• Dacă R3C3 = 8 ⇒ atunci R3C6 = 2.\n• În ambele cazuri, 2 și 8 sunt deja folosite pe rândul R3!",
            tipEn = "Look for matching 2-note cells — they often immediately expose Naked Singles.",
            tipRo = "Caută celule identice cu doar 2 note — ele deblochează imediat alte cifre.",
            board = boardWith(
                18 to 1, 19 to 5, 22 to 7, 25 to 9
            ),
            peerCells = rowSet(2),
            notes = mapOf(
                20 to listOf(2, 8),
                21 to listOf(2, 3, 4, 8),
                23 to listOf(2, 8),
                24 to listOf(3, 4, 6, 8),
                26 to listOf(2, 4, 6)
            ),
            focusCells = setOf(20, 23),
            eliminateNotes = mapOf(
                21 to listOf(2, 8),
                24 to listOf(8),
                26 to listOf(2)
            ),
            steps = listOf(
                StrategyStep(
                    titleEn = "Find two identical pairs",
                    titleRo = "Găsește două perechi identice",
                    bodyEn = "On row R3, both R3C3 and R3C6 contain strictly {2, 8}.",
                    bodyRo = "Pe rândul R3, atât R3C3 cât și R3C6 au strict candidații {2, 8}.",
                    highlightRows = setOf(2),
                    primaryCells = setOf(20, 23),
                    connectorPairs = listOf(20 to 23)
                ),
                StrategyStep(
                    titleEn = "Both digits are reserved",
                    titleRo = "Ambele cifre sunt rezervate",
                    bodyEn = "2 and 8 can only occupy R3C3 and R3C6 (in one order or the other).",
                    bodyRo = "Cifrele 2 și 8 ocupă sigur R3C3 și R3C6 (într-o ordine sau alta).",
                    highlightRows = setOf(2),
                    primaryCells = setOf(20, 23),
                    secondaryCells = setOf(21, 24, 26)
                ),
                StrategyStep(
                    titleEn = "Remove 2 and 8 elsewhere",
                    titleRo = "Elimină 2 și 8 din restul rândului",
                    bodyEn = "Erase 2 & 8 from R3C4, 8 from R3C7, and 2 from R3C9!",
                    bodyRo = "Șterge 2 și 8 din R3C4, 8 din R3C7 și 2 din R3C9!",
                    highlightRows = setOf(2),
                    primaryCells = setOf(20, 23),
                    showEliminations = true
                )
            )
        ),

        StrategyLesson(
            id = "locked_candidates",
            tier = StrategyTier.INTERMEDIATE,
            legendMode = StrategyLegendMode.FISH,
            focusDigit = 4,
            titleEn = "Locked Candidates",
            titleRo = "Candidați blocați",
            summaryEn = "When every possible spot for a digit (here 4) inside a 3×3 box sits on the same row, you can remove 4 from the rest of that row outside the box.",
            summaryRo = "Dacă toți candidații unei cifre (aici 4) dintr-un bloc 3×3 se află pe același rând, poți elimina 4 din restul acelui rând.",
            whyItWorksEn = "Box 1 must place a 4 somewhere, and its only options are R2C1 and R2C2 — both inside Row R2. Therefore Row R2's 4 MUST be inside Box 1!",
            whyItWorksRo = "• Blocul 1 trebuie să conțină cifra 4.\n• Singurele ei locuri sunt R2C1 și R2C2 — ambele pe rândul R2.\n• Deci cifra 4 de pe rândul R2 este sigur în blocul 1 → o eliminăm din restul rândului!",
            tipEn = "Works both ways: Box → Line and Line → Box.",
            tipRo = "Funcționează în ambele sensuri: Bloc → Rând/Coloană și invers.",
            board = boardWith(
                0 to 1, 1 to 2, 2 to 6, 18 to 7, 19 to 8, 20 to 9
            ),
            peerCells = boxSet(0) + rowSet(1),
            notes = mapOf(
                9 to listOf(3, 4, 5),
                10 to listOf(4, 5),
                13 to listOf(3, 4, 5),
                15 to listOf(4, 8)
            ),
            focusCells = setOf(9, 10),
            eliminateNotes = mapOf(
                13 to listOf(4),
                15 to listOf(4)
            ),
            steps = listOf(
                StrategyStep(
                    titleEn = "Check Box 1 for digit 4",
                    titleRo = "Caută cifra 4 în blocul 1",
                    bodyEn = "Inside Box 1, candidate 4 appears only in R2C1 and R2C2.",
                    bodyRo = "În blocul 1, candidatul 4 apare doar în R2C1 și R2C2.",
                    highlightBoxes = setOf(0),
                    primaryCells = setOf(9, 10),
                    emphasizeDigit = 4
                ),
                StrategyStep(
                    titleEn = "Notice they share Row R2",
                    titleRo = "Observă că sunt pe același rând",
                    bodyEn = "Both cells lie on Row R2, so 4 is locked into Box 1 along R2.",
                    bodyRo = "Ambele sunt pe rândul R2, deci 4 este blocat acolo pentru tot rândul R2.",
                    highlightBoxes = setOf(0),
                    highlightRows = setOf(1),
                    primaryCells = setOf(9, 10),
                    connectorPairs = listOf(9 to 10),
                    emphasizeDigit = 4
                ),
                StrategyStep(
                    titleEn = "Remove 4 outside Box 1",
                    titleRo = "Elimină 4 din afara blocului",
                    bodyEn = "Eliminate 4 from R2C5 and R2C7.",
                    bodyRo = "Elimină cifra 4 din R2C5 și R2C7.",
                    highlightRows = setOf(1),
                    primaryCells = setOf(9, 10),
                    showEliminations = true,
                    emphasizeDigit = 4
                )
            )
        ),

        StrategyLesson(
            id = "hidden_pair",
            tier = StrategyTier.INTERMEDIATE,
            legendMode = StrategyLegendMode.SUBSET,
            titleEn = "Hidden Pair",
            titleRo = "Pereche ascunsă (Hidden Pair)",
            summaryEn = "If two digits (here 5 and 9) can only appear in the exact same two cells of a unit, strip every other candidate from those two cells.",
            summaryRo = "Dacă două cifre (aici 5 și 9) încap doar în aceleași două celule ale unui grup, șterge toți ceilalți candidați din acele două celule.",
            whyItWorksEn = "Digits 5 and 9 appear nowhere else in Box 1 except R2C1 and R2C3. Two digits need two cells — leaving zero room for 4, 7, or 8 inside them.",
            whyItWorksRo = "• În blocul 1, cifrele 5 și 9 apar doar în R2C1 și R2C3.\n• 2 cifre ocupă complet 2 celule.\n• Prin urmare, ceilalți candidați (4, 7, 8) din acele două celule pot fi șterși.",
            tipEn = "Unlike Naked Pairs, extra clutter hides them — count how often each digit appears.",
            tipRo = "Numără de câte ori apare fiecare cifră în bloc ca să o descoperi.",
            board = boardWith(0 to 1, 1 to 2, 2 to 3),
            peerCells = boxSet(0),
            notes = mapOf(
                9 to listOf(4, 5, 8, 9),
                10 to listOf(4, 6, 7),
                11 to listOf(4, 5, 7, 9),
                18 to listOf(6, 7, 8),
                19 to listOf(4, 7, 8)
            ),
            focusCells = setOf(9, 11),
            eliminateNotes = mapOf(
                9 to listOf(4, 8),
                11 to listOf(4, 7)
            ),
            steps = listOf(
                StrategyStep(
                    titleEn = "Locate digits 5 and 9",
                    titleRo = "Localizează cifrele 5 și 9",
                    bodyEn = "Scan Box 1: only R2C1 and R2C3 list 5 and 9.",
                    bodyRo = "Scanează blocul 1: doar R2C1 și R2C3 conțin 5 și 9.",
                    highlightBoxes = setOf(0),
                    primaryCells = setOf(9, 11),
                    secondaryCells = setOf(10, 18, 19)
                ),
                StrategyStep(
                    titleEn = "Lock {5, 9} inside both cells",
                    titleRo = "Blochează {5, 9} în cele 2 celule",
                    bodyEn = "Because 5 and 9 have no other home in Box 1, they take both cells completely.",
                    bodyRo = "Deoarece 5 și 9 nu au alt loc în blocul 1, ocupă în întregime cele două celule.",
                    highlightBoxes = setOf(0),
                    primaryCells = setOf(9, 11),
                    connectorPairs = listOf(9 to 11)
                ),
                StrategyStep(
                    titleEn = "Clear extra notes",
                    titleRo = "Elimină notele în plus",
                    bodyEn = "Delete 4, 8 from R2C1 and 4, 7 from R2C3 — leaving a clean {5, 9} pair!",
                    bodyRo = "Șterge 4, 8 din R2C1 și 4, 7 din R2C3 — rămâne o pereche curată {5, 9}!",
                    highlightBoxes = setOf(0),
                    primaryCells = setOf(9, 11),
                    showEliminations = true
                )
            )
        ),

        StrategyLesson(
            id = "naked_triple",
            tier = StrategyTier.INTERMEDIATE,
            legendMode = StrategyLegendMode.SUBSET,
            titleEn = "Naked Triple",
            titleRo = "Triplet liber (Naked Triple)",
            summaryEn = "Three cells in a unit whose combined candidates use strictly 3 digits ({1,4}, {4,7}, {1,7}) lock all 3 digits, removing them from every other cell in the unit.",
            summaryRo = "Trei celule dintr-un grup ale căror note combinate folosesc strict 3 cifre ({1,4}, {4,7}, {1,7}) blochează acele 3 cifre, eliminându-le din restul grupului.",
            whyItWorksEn = "3 cells must hold 3 distinct digits drawn strictly from {1, 4, 7}. So every digit in {1, 4, 7} MUST be used inside {R5C3, R5C4, R5C5}.",
            whyItWorksRo = "• 3 celule au nevoie de 3 cifre diferite din mulțimea {1, 4, 7}.\n• Indiferent de combinație, 1, 4 și 7 sunt toate consumate în R5C3, R5C4 și R5C5.\n• Nicio altă celulă de pe R5 nu mai poate conține 1, 4 sau 7.",
            tipEn = "Each cell doesn't need all 3 notes — only their union must equal 3 digits.",
            tipRo = "Nu trebuie ca fiecare celulă să aibă toate 3 cifrele; contează reuniunea lor.",
            board = boardWith(36 to 2, 37 to 8, 44 to 9),
            peerCells = rowSet(4),
            notes = mapOf(
                38 to listOf(1, 4),
                39 to listOf(4, 7),
                40 to listOf(1, 7),
                41 to listOf(1, 3, 5, 7),
                42 to listOf(3, 4, 5, 6),
                43 to listOf(5, 6)
            ),
            focusCells = setOf(38, 39, 40),
            eliminateNotes = mapOf(
                41 to listOf(1, 7),
                42 to listOf(4)
            ),
            steps = listOf(
                StrategyStep(
                    titleEn = "Spot 3 cells using 3 digits",
                    titleRo = "Găsește 3 celule cu exact 3 cifre",
                    bodyEn = "On Row R5: R5C3={1,4}, R5C4={4,7}, R5C5={1,7}. Union = {1, 4, 7}!",
                    bodyRo = "Pe R5: R5C3={1,4}, R5C4={4,7}, R5C5={1,7}. Reuniunea = {1, 4, 7}!",
                    highlightRows = setOf(4),
                    primaryCells = setOf(38, 39, 40),
                    connectorPairs = listOf(38 to 39, 39 to 40)
                ),
                StrategyStep(
                    titleEn = "Digits 1, 4, 7 are consumed",
                    titleRo = "Cifrele 1, 4 și 7 sunt consumate",
                    bodyEn = "Because 3 cells consume 3 digits, no other cell in R5 can use 1, 4, or 7.",
                    bodyRo = "Cum 3 celule consumă exact 3 cifre, restul rândului R5 nu mai poate folosi 1, 4 sau 7.",
                    highlightRows = setOf(4),
                    primaryCells = setOf(38, 39, 40),
                    secondaryCells = setOf(41, 42)
                ),
                StrategyStep(
                    titleEn = "Eliminate from peers",
                    titleRo = "Elimină din celulele vecine",
                    bodyEn = "Remove 1, 7 from R5C6 and 4 from R5C7.",
                    bodyRo = "Elimină 1, 7 din R5C6 și 4 din R5C7.",
                    highlightRows = setOf(4),
                    primaryCells = setOf(38, 39, 40),
                    showEliminations = true
                )
            )
        ),

        StrategyLesson(
            id = "hidden_triple",
            tier = StrategyTier.INTERMEDIATE,
            legendMode = StrategyLegendMode.SUBSET,
            titleEn = "Hidden Triple",
            titleRo = "Triplet ascuns (Hidden Triple)",
            summaryEn = "When 3 digits (here 4, 5, and 8) appear strictly inside the same 3 cells of a unit, every other candidate in those 3 cells can be deleted.",
            summaryRo = "Când 3 cifre (aici 4, 5 și 8) apar DOAR în aceleași 3 celule dintr-un grup, toți ceilalți candidați din acele 3 celule se pot șterge.",
            whyItWorksEn = "Digits 4, 5, and 8 appear nowhere else on Row R7 outside {R7C3, R7C4, R7C7}. Three digits must fill those 3 cells completely.",
            whyItWorksRo = "• Pe rândul R7, cifrele 4, 5 și 8 apar strict în R7C3, R7C4 și R7C7.\n• Deci ceilalți candidați (1, 2, 6, 7) nu au loc acolo și se elimină.",
            tipEn = "Look for 3 digits that appear only 2–3 times inside a single row, column, or box.",
            tipRo = "Caută 3 cifre care apar doar de 2–3 ori într-un grup.",
            board = boardWith(54 to 9, 55 to 2),
            peerCells = rowSet(6),
            notes = mapOf(
                56 to listOf(1, 4, 5),
                57 to listOf(4, 6, 8),
                58 to listOf(1, 3, 6),
                59 to listOf(3, 6, 7),
                60 to listOf(5, 7, 8)
            ),
            focusCells = setOf(56, 57, 60),
            eliminateNotes = mapOf(
                56 to listOf(1),
                57 to listOf(6),
                60 to listOf(7)
            ),
            steps = listOf(
                StrategyStep(
                    titleEn = "Count where 4, 5, 8 appear",
                    titleRo = "Numără aparițiile lui 4, 5 și 8",
                    bodyEn = "On Row R7, digits 4, 5, and 8 ONLY exist inside R7C3, R7C4, and R7C7.",
                    bodyRo = "Pe R7, cifrele 4, 5 și 8 apar DOAR în R7C3, R7C4 și R7C7.",
                    highlightRows = setOf(6),
                    primaryCells = setOf(56, 57, 60),
                    secondaryCells = setOf(58, 59)
                ),
                StrategyStep(
                    titleEn = "3 digits lock 3 cells",
                    titleRo = "3 cifre blochează 3 celule",
                    bodyEn = "No extra digit can squeeze into those 3 cells without leaving 4, 5, or 8 homeless.",
                    bodyRo = "Nicio altă cifră nu poate ocupa aceste celule fără să lase una din {4,5,8} fără loc.",
                    highlightRows = setOf(6),
                    primaryCells = setOf(56, 57, 60),
                    connectorPairs = listOf(56 to 57, 57 to 60)
                ),
                StrategyStep(
                    titleEn = "Erase extra candidates",
                    titleRo = "Șterge candidații în plus",
                    bodyEn = "Delete 1 from R7C3, 6 from R7C4, and 7 from R7C7.",
                    bodyRo = "Elimină 1 din R7C3, 6 din R7C4 și 7 din R7C7.",
                    highlightRows = setOf(6),
                    primaryCells = setOf(56, 57, 60),
                    showEliminations = true
                )
            )
        ),

        StrategyLesson(
            id = "naked_quadruple",
            tier = StrategyTier.INTERMEDIATE,
            legendMode = StrategyLegendMode.SUBSET,
            titleEn = "Naked Quadruple",
            titleRo = "Cvadruplet liber (Naked Quad)",
            summaryEn = "Four cells in a unit whose combined notes contain strictly 4 digits ({1, 2, 3, 4}) remove those 4 digits from all other cells in that unit.",
            summaryRo = "Patru celule dintr-un grup ale căror note combinate conțin strict 4 cifre ({1, 2, 3, 4}) elimină acele cifre din restul grupului.",
            whyItWorksEn = "R3C2, R3C3, R3C4, and R3C5 only hold candidates from {1, 2, 3, 4}. Four cells consume all four digits, leaving {5, 6} for R3C6 and R3C7.",
            whyItWorksRo = "• Cele 4 celule R3C2–R3C5 folosesc strict cifrele {1, 2, 3, 4}.\n• Astfel, 1, 2, 3 și 4 sunt toate ocupate în aceste 4 celule.\n• Restul celulelor de pe R3 (R3C6, R3C7) pierd orice candidat din {1, 2, 3, 4}.",
            tipEn = "Easier to spot when a row or column has 5–6 empty cells remaining.",
            tipRo = "Cel mai ușor de văzut când un grup are 5–6 celule goale rămase.",
            board = boardWith(18 to 9, 25 to 8, 26 to 7),
            peerCells = rowSet(2),
            notes = mapOf(
                19 to listOf(1, 2),
                20 to listOf(2, 3),
                21 to listOf(3, 4),
                22 to listOf(1, 4),
                23 to listOf(2, 4, 5, 6),
                24 to listOf(1, 5, 6)
            ),
            focusCells = setOf(19, 20, 21, 22),
            eliminateNotes = mapOf(
                23 to listOf(2, 4),
                24 to listOf(1)
            ),
            steps = listOf(
                StrategyStep(
                    titleEn = "Identify 4 cells = 4 digits",
                    titleRo = "Identifică 4 celule = 4 cifre",
                    bodyEn = "On Row R3, cells R3C2–R3C5 contain only {1,2}, {2,3}, {3,4}, {1,4}.",
                    bodyRo = "Pe R3, celulele R3C2–R3C5 conțin doar {1,2}, {2,3}, {3,4}, {1,4}.",
                    highlightRows = setOf(2),
                    primaryCells = setOf(19, 20, 21, 22),
                    connectorPairs = listOf(19 to 22)
                ),
                StrategyStep(
                    titleEn = "Reserve {1, 2, 3, 4}",
                    titleRo = "Rezervă {1, 2, 3, 4}",
                    bodyEn = "All four digits must fit inside R3C2–R3C5 — leaving zero copies for R3C6 or R3C7.",
                    bodyRo = "Toate 4 cifrele sunt blocate în R3C2–R3C5 — nu mai rămân pentru R3C6 sau R3C7.",
                    highlightRows = setOf(2),
                    primaryCells = setOf(19, 20, 21, 22),
                    secondaryCells = setOf(23, 24)
                ),
                StrategyStep(
                    titleEn = "Clean up remaining cells",
                    titleRo = "Curăță celulele rămase",
                    bodyEn = "Eliminate 2, 4 from R3C6 and 1 from R3C7 — revealing a clean {5, 6} pair!",
                    bodyRo = "Elimină 2, 4 din R3C6 și 1 din R3C7 — rămâne o pereche {5, 6}!",
                    highlightRows = setOf(2),
                    primaryCells = setOf(19, 20, 21, 22),
                    showEliminations = true
                )
            )
        ),

        StrategyLesson(
            id = "hidden_quadruple",
            tier = StrategyTier.INTERMEDIATE,
            legendMode = StrategyLegendMode.SUBSET,
            titleEn = "Hidden Quadruple",
            titleRo = "Cvadruplet ascuns (Hidden Quad)",
            summaryEn = "When 4 digits ({1, 2, 3, 4}) appear strictly inside the same 4 cells of a unit, every other candidate in those 4 cells can be deleted.",
            summaryRo = "Când 4 cifre ({1, 2, 3, 4}) apar exclusiv în aceleași 4 celule ale unui grup, toți ceilalți candidați din acele 4 celule se pot șterge.",
            whyItWorksEn = "On Row R4, digits 1, 2, 3, and 4 ONLY appear inside R4C2, R4C3, R4C4, and R4C5. Four digits need all four cells — so 5, 7, 8 must be removed from them.",
            whyItWorksRo = "• Pe R4, cifrele 1, 2, 3 și 4 apar DOAR în R4C2–R4C5.\n• Cele 4 celule sunt ocupate integral de aceste 4 cifre.\n• Elimină toți ceilalți candidați (5, 6, 7, 8) din ele.",
            tipEn = "Often easier to notice as the complement of a Naked Pair or Naked Triple!",
            tipRo = "Deseori e mai ușor să vezi complementul (o pereche sau triplet liber).",
            board = boardWith(27 to 9),
            peerCells = rowSet(3),
            notes = mapOf(
                28 to listOf(1, 2, 5, 6),
                29 to listOf(2, 3, 7),
                30 to listOf(3, 4, 8),
                31 to listOf(1, 4, 5, 8),
                32 to listOf(5, 6, 7),
                33 to listOf(6, 7, 8)
            ),
            focusCells = setOf(28, 29, 30, 31),
            eliminateNotes = mapOf(
                28 to listOf(5, 6),
                29 to listOf(7),
                30 to listOf(8),
                31 to listOf(5, 8)
            ),
            steps = listOf(
                StrategyStep(
                    titleEn = "Find 4 confined digits",
                    titleRo = "Găsește 4 cifre limitate",
                    bodyEn = "Digits 1, 2, 3, and 4 appear only in R4C2–R4C5 (nowhere in R4C6–R4C7).",
                    bodyRo = "Cifrele 1, 2, 3 și 4 apar doar în R4C2–R4C5 (nu și în R4C6–R4C7).",
                    highlightRows = setOf(3),
                    primaryCells = setOf(28, 29, 30, 31),
                    secondaryCells = setOf(32, 33)
                ),
                StrategyStep(
                    titleEn = "Lock those 4 cells",
                    titleRo = "Blochează cele 4 celule",
                    bodyEn = "No extra candidate can remain inside R4C2–R4C5.",
                    bodyRo = "Niciun alt candidat nu poate rămâne în R4C2–R4C5.",
                    highlightRows = setOf(3),
                    primaryCells = setOf(28, 29, 30, 31),
                    connectorPairs = listOf(28 to 31)
                ),
                StrategyStep(
                    titleEn = "Strip the extras",
                    titleRo = "Elimină candidații în plus",
                    bodyEn = "Remove 5, 6 from R4C2, 7 from R4C3, 8 from R4C4, and 5, 8 from R4C5.",
                    bodyRo = "Elimină 5, 6 din R4C2, 7 din R4C3, 8 din R4C4 și 5, 8 din R4C5.",
                    highlightRows = setOf(3),
                    primaryCells = setOf(28, 29, 30, 31),
                    showEliminations = true
                )
            )
        ),

        // ==================== ADVANCED (5) ====================
        StrategyLesson(
            id = "xy_wing",
            tier = StrategyTier.ADVANCED,
            legendMode = StrategyLegendMode.WING,
            focusDigit = 9,
            pivotCells = setOf(10),
            titleEn = "XY-Wing",
            titleRo = "XY-Wing",
            summaryEn = "A 2-candidate Pivot {1, 2} sees two 2-candidate Wings {1, 9} and {2, 9}. Regardless of which value the Pivot takes, one Wing MUST become 9 — so delete 9 from any cell seeing BOTH Wings.",
            summaryRo = "Un Pivot cu 2 note {1, 2} vede două Aripi {1, 9} și {2, 9}. Indiferent ce valoare alege Pivotul, una dintre Aripi DEVINE sigur 9 — elimină 9 din orice celulă care vede AMBELE Aripi.",
            whyItWorksEn = "• Case 1: If Pivot R2C2 = 1 → Wing A (R2C7) cannot be 1 → so R2C7 = 9!\n• Case 2: If Pivot R2C2 = 2 → Wing B (R5C2) cannot be 2 → so R5C2 = 9!\n• Either way, R5C7 sees both Wings (Row R5 & Col C7), so R5C7 can NEVER be 9.",
            whyItWorksRo = "• Cazul 1: Dacă Pivotul R2C2 = 1 ⇒ Aripa R2C7 nu mai poate fi 1 ⇒ deci R2C7 = 9!\n• Cazul 2: Dacă Pivotul R2C2 = 2 ⇒ Aripa R5C2 nu mai poate fi 2 ⇒ deci R5C2 = 9!\n• În ambele cazuri, una dintre Aripi este 9. R5C7 le vede pe AMBELE (C7 și R5), deci R5C7 NU poate fi 9.",
            tipEn = "Look for three bi-value cells (exactly 2 notes each) forming an L-shape.",
            tipRo = "Caută 3 celule cu exact 2 note fiecare care formează un colț în formă de L.",
            board = boardWith(),
            notes = mapOf(
                10 to listOf(1, 2), // R2C2 Pivot {X=1, Y=2}
                15 to listOf(1, 9), // R2C7 Wing A {X=1, Z=9}
                37 to listOf(2, 9), // R5C2 Wing B {Y=2, Z=9}
                42 to listOf(3, 9)  // R5C7 sees both R2C7 (C7) & R5C2 (R5)!
            ),
            focusCells = setOf(10, 15, 37),
            peerCells = setOf(10, 15, 37, 42),
            eliminateNotes = mapOf(42 to listOf(9)),
            steps = listOf(
                StrategyStep(
                    titleEn = "Spot Pivot & two Wings",
                    titleRo = "Găsește Pivotul și cele 2 Aripi",
                    bodyEn = "Pivot R2C2={1,2} connects to Wing A R2C7={1,9} (same row R2) and Wing B R5C2={2,9} (same column C2).",
                    bodyRo = "Pivotul R2C2={1,2} (mov) vede Aripa R2C7={1,9} (pe rândul R2) și Aripa R5C2={2,9} (pe coloana C2).",
                    primaryCells = setOf(10),
                    secondaryCells = setOf(15, 37),
                    connectorPairs = listOf(10 to 15, 10 to 37),
                    emphasizeDigit = 9
                ),
                StrategyStep(
                    titleEn = "Test both Pivot choices",
                    titleRo = "Testează ambele opțiuni ale Pivotului",
                    bodyEn = "If R2C2=1 then R2C7=9. If R2C2=2 then R5C2=9. So 9 is GUARANTEED in one of the two yellow Wings!",
                    bodyRo = "Dacă R2C2=1 ⇒ R2C7=9. Dacă R2C2=2 ⇒ R5C2=9. Deci 9 apare GARANTAT într-una dintre aripile galbene!",
                    primaryCells = setOf(10),
                    secondaryCells = setOf(15, 37),
                    highlightRows = setOf(4),
                    highlightCols = setOf(6),
                    connectorPairs = listOf(10 to 15, 10 to 37),
                    emphasizeDigit = 9
                ),
                StrategyStep(
                    titleEn = "Remove 9 at the intersection",
                    titleRo = "Elimină 9 din intersecție",
                    bodyEn = "R5C7 sits on both R5 (seeing Wing B) and C7 (seeing Wing A), so remove 9 from R5C7!",
                    bodyRo = "R5C7 vede ambele aripi (R5 și C7), deci NU poate fi niciodată 9 — îl eliminăm!",
                    primaryCells = setOf(10),
                    secondaryCells = setOf(15, 37),
                    connectorPairs = listOf(15 to 42, 37 to 42),
                    showEliminations = true,
                    emphasizeDigit = 9
                )
            )
        ),

        StrategyLesson(
            id = "x_wing",
            tier = StrategyTier.ADVANCED,
            legendMode = StrategyLegendMode.FISH,
            focusDigit = 4,
            titleEn = "X-Wing",
            titleRo = "X-Wing",
            summaryEn = "When a digit (here 4) has ONLY 2 spots in each of 2 rows and those spots align on the exact same 2 columns, delete 4 from all other rows inside those 2 columns.",
            summaryRo = "Când o cifră (aici 4) are DOAR 2 poziții pe fiecare din 2 rânduri diferite, aliniate pe aceleași 2 coloane, elimină 4 din restul celor 2 coloane.",
            whyItWorksEn = "• Rows R2 and R7 need two 4s total, restricted solely to columns C3 and C7.\n• That forces ONE diagonal pair: either (R2C3 & R7C7) or (R2C7 & R7C3).\n• Either way, both C3 and C7 receive their 4 — so remove 4 from R4C3 and R5C7!",
            whyItWorksRo = "• Rândurile R2 și R7 trebuie să aibă câte un 4, doar în coloanele C3 și C7.\n• Singurele 2 variante sunt diagonalele: (R2C3 + R7C7) SAU (R2C7 + R7C3).\n• În ambele cazuri, coloanele C3 și C7 au deja cifra 4 → eliminăm 4 din R4C3 și R5C7!",
            tipEn = "Look for a clean rectangle where a single digit appears exactly twice per row.",
            tipRo = "Caută un dreptunghi format de o cifră care apare de exact 2 ori pe fiecare rând.",
            board = boardWith(),
            notes = mapOf(
                11 to listOf(4, 7), // R2C3
                15 to listOf(4, 8), // R2C7
                56 to listOf(4, 5), // R7C3
                60 to listOf(4, 9), // R7C7
                29 to listOf(3, 4), // R4C3 elim
                42 to listOf(2, 4)  // R5C7 elim
            ),
            peerCells = colSet(2) + colSet(6),
            focusCells = setOf(11, 15, 56, 60),
            eliminateNotes = mapOf(
                29 to listOf(4),
                42 to listOf(4)
            ),
            steps = listOf(
                StrategyStep(
                    titleEn = "Scan 2 rows with 2 spots each",
                    titleRo = "Găsește 2 rânduri cu câte 2 poziții",
                    bodyEn = "On R2 and R7, digit 4 appears ONLY in columns C3 and C7 (4 corners of a rectangle).",
                    bodyRo = "Pe rândurile R2 și R7, cifra 4 apare DOAR în coloanele C3 și C7 (formând un dreptunghi).",
                    highlightRows = setOf(1, 6),
                    primaryCells = setOf(11, 15, 56, 60),
                    connectorPairs = listOf(11 to 15, 56 to 60),
                    emphasizeDigit = 4
                ),
                StrategyStep(
                    titleEn = "Lock both diagonals",
                    titleRo = "Blochează cele 2 coloane",
                    bodyEn = "Either the ↘ diagonal or the ↙ diagonal holds both 4s. Either way, C3 and C7 are full!",
                    bodyRo = "Ori diagonala ↘, ori diagonala ↙ va conține ambii 4. Oricum, C3 și C7 își primesc cifra 4!",
                    highlightRows = setOf(1, 6),
                    highlightCols = setOf(2, 6),
                    primaryCells = setOf(11, 15, 56, 60),
                    connectorPairs = listOf(11 to 60, 15 to 56),
                    emphasizeDigit = 4
                ),
                StrategyStep(
                    titleEn = "Remove 4 along C3 and C7",
                    titleRo = "Elimină 4 din restul lui C3 și C7",
                    bodyEn = "Any other 4 in C3 or C7 (R4C3 and R5C7) is impossible — remove it!",
                    bodyRo = "Orice alt 4 pe C3 sau C7 (R4C3 și R5C7) este imposibil — îl ștergem!",
                    highlightCols = setOf(2, 6),
                    primaryCells = setOf(11, 15, 56, 60),
                    connectorPairs = listOf(11 to 15, 15 to 60, 60 to 56, 56 to 11),
                    showEliminations = true,
                    emphasizeDigit = 4
                )
            )
        ),

        StrategyLesson(
            id = "swordfish",
            tier = StrategyTier.ADVANCED,
            legendMode = StrategyLegendMode.FISH,
            focusDigit = 5,
            titleEn = "Swordfish",
            titleRo = "Swordfish",
            summaryEn = "The 3×3 big brother of X-Wing: 3 rows where a digit (here 5) fits ONLY inside the same 3 columns lock that digit into those 3 columns, eliminating it elsewhere in those columns.",
            summaryRo = "Versiunea 3×3 a lui X-Wing: 3 rânduri unde o cifră (aici 5) apare DOAR în aceleași 3 coloane blochează cifra în acele coloane — o eliminăm din restul lor.",
            whyItWorksEn = "• Rows R2, R4, and R8 must place THREE 5s in total.\n• Every single spot sits inside columns {C2, C5, C8} (only 3 columns!).\n• Therefore, each column C2, C5, and C8 MUST receive one of those three 5s → eliminate 5 from all other rows in C2, C5, C8 (R6C2 & R6C8)!",
            whyItWorksRo = "• Rândurile R2, R4 și R8 trebuie să plaseze în total 3 cifre de 5.\n• Toate pozițiile posibile cad strict în 3 coloane: C2, C5 și C8.\n• Ca să nu rămână nicio coloană fără 5, fiecare din C2, C5, C8 își ia un 5 din aceste 3 rânduri → eliminăm 5 din restul coloanelor (R6C2 și R6C8)!",
            tipEn = "Each row only needs 2 or 3 spots — as long as all spots across the 3 rows fit in 3 columns.",
            tipRo = "Fiecare rând poate avea 2 sau 3 poziții, cât timp toate intră în exact 3 coloane.",
            board = boardWith(),
            notes = mapOf(
                10 to listOf(5, 7), // R2C2
                13 to listOf(5, 8), // R2C5
                31 to listOf(5, 2), // R4C5
                34 to listOf(5, 9), // R4C8
                64 to listOf(5, 1), // R8C2
                70 to listOf(5, 3), // R8C8
                46 to listOf(4, 5), // R6C2 elim
                52 to listOf(5, 6)  // R6C8 elim
            ),
            peerCells = colSet(1) + colSet(4) + colSet(7),
            focusCells = setOf(10, 13, 31, 34, 64, 70),
            eliminateNotes = mapOf(
                46 to listOf(5),
                52 to listOf(5)
            ),
            steps = listOf(
                StrategyStep(
                    titleEn = "Check the 3 rows for digit 5",
                    titleRo = "Observă cele 3 rânduri pentru 5",
                    bodyEn = "On R2, R4, and R8, digit 5 only fits in columns C2, C5, and C8:\n• R2 → C2, C5\n• R4 → C5, C8\n• R8 → C2, C8",
                    bodyRo = "Pe R2, R4 și R8, cifra 5 încape doar în coloanele C2, C5 și C8:\n• R2 → C2, C5\n• R4 → C5, C8\n• R8 → C2, C8",
                    highlightRows = setOf(1, 3, 7),
                    primaryCells = setOf(10, 13, 31, 34, 64, 70),
                    emphasizeDigit = 5
                ),
                StrategyStep(
                    titleEn = "3 rows fill all 3 columns",
                    titleRo = "3 rânduri ocupă toate 3 coloanele",
                    bodyEn = "3 rows need 3 copies of 5, and there are only 3 columns available — so C2, C5, and C8 each get one 5 inside this loop!",
                    bodyRo = "Avem 3 rânduri și doar 3 coloane (C2, C5, C8) — deci FIECARE coloană primește câte un 5 chiar din acest tipar!",
                    highlightRows = setOf(1, 3, 7),
                    highlightCols = setOf(1, 4, 7),
                    primaryCells = setOf(10, 13, 31, 34, 64, 70),
                    connectorPairs = listOf(10 to 13, 13 to 31, 31 to 34, 34 to 70, 70 to 64, 64 to 10),
                    emphasizeDigit = 5
                ),
                StrategyStep(
                    titleEn = "Delete extra 5s in C2, C5, C8",
                    titleRo = "Elimină ceilalți 5 din C2, C5, C8",
                    bodyEn = "Any 5 outside rows R2/R4/R8 inside those 3 columns (R6C2 and R6C8) is impossible — remove it!",
                    bodyRo = "Orice 5 aflat în afara rândurilor R2/R4/R8 pe aceste 3 coloane (R6C2 și R6C8) este imposibil — îl ștergem!",
                    highlightCols = setOf(1, 4, 7),
                    primaryCells = setOf(10, 13, 31, 34, 64, 70),
                    connectorPairs = listOf(10 to 13, 13 to 31, 31 to 34, 34 to 70, 70 to 64, 64 to 10),
                    showEliminations = true,
                    emphasizeDigit = 5
                )
            )
        ),

        StrategyLesson(
            id = "jellyfish",
            tier = StrategyTier.ADVANCED,
            legendMode = StrategyLegendMode.FISH,
            focusDigit = 6,
            titleEn = "Jellyfish",
            titleRo = "Jellyfish",
            summaryEn = "The 4×4 fish pattern: if a digit (here 6) on 4 rows is restricted strictly to 4 columns, every other row inside those 4 columns loses 6.",
            summaryRo = "Modelul de tip „pește” 4×4: dacă o cifră (aici 6) pe 4 rânduri poate sta DOAR în 4 coloane, ea se elimină din toate celelalte rânduri ale acelor 4 coloane.",
            whyItWorksEn = "• Count the math: Rows R2, R4, R6, and R8 MUST place FOUR 6s in total.\n• Every single possible spot for 6 on those 4 rows lies strictly inside columns {C1, C3, C6, C7} — exactly 4 columns!\n• Think of placing 4 rooks on 4 rows and 4 columns: NO column can stay empty, so all four 6s belong to this closed loop.\n• Therefore R3C3 and R5C6 (same columns, different rows) can NEVER be 6!",
            whyItWorksRo = "• Numără logic: rândurile R2, R4, R6 și R8 au nevoie de EXACT 4 cifre de 6.\n• Toate locurile posibile pentru 6 pe aceste 4 rânduri sunt strict în coloanele {C1, C3, C6, C7} — doar 4 coloane!\n• Ca la 4 turnuri pe tabla de șah: fiecare din cele 4 coloane își primește OBLIGATORIU cifra 6 din acest lanț.\n• Rezultat: R3C3 (pe C3) și R5C6 (pe C6) NU pot fi niciodată 6!",
            tipEn = "Same idea as X-Wing (2×2) and Swordfish (3×3), just scaled to 4 rows & 4 columns!",
            tipRo = "Exact aceeași idee ca X-Wing (2×2) și Swordfish (3×3), dar întinsă pe 4 rânduri și 4 coloane!",
            board = boardWith(),
            notes = mapOf(
                // Exact 4x4 cyclic Jellyfish loop on rows {1,3,5,7} x cols {0,2,5,6}!
                9 to listOf(6, 2),  // R2C1
                11 to listOf(6, 4), // R2C3
                29 to listOf(6, 3), // R4C3
                32 to listOf(6, 8), // R4C6
                50 to listOf(6, 1), // R6C6
                51 to listOf(6, 5), // R6C7
                69 to listOf(6, 9), // R8C7
                63 to listOf(6, 7), // R8C1
                // Eliminations strictly inside cols {C3=2, C6=5}, outside rows {1,3,5,7}!
                20 to listOf(6, 9), // R3C3 elim
                41 to listOf(6, 4)  // R5C6 elim
            ),
            peerCells = colSet(0) + colSet(2) + colSet(5) + colSet(6),
            focusCells = setOf(9, 11, 29, 32, 50, 51, 69, 63),
            eliminateNotes = mapOf(
                20 to listOf(6),
                41 to listOf(6)
            ),
            steps = listOf(
                StrategyStep(
                    titleEn = "1 · Spot 4 rows locked to 4 columns",
                    titleRo = "1 · Găsește 4 rânduri în 4 coloane",
                    bodyEn = "For digit 6, check rows R2, R4, R6, and R8:\n• R2 → C1, C3\n• R4 → C3, C6\n• R6 → C6, C7\n• R8 → C7, C1\nOnly 4 columns total!",
                    bodyRo = "Pentru cifra 6, verifică rândurile R2, R4, R6 și R8:\n• R2 → C1, C3\n• R4 → C3, C6\n• R6 → C6, C7\n• R8 → C7, C1\nDoar 4 coloane în total!",
                    highlightRows = setOf(1, 3, 5, 7),
                    primaryCells = setOf(9, 11, 29, 32, 50, 51, 69, 63),
                    emphasizeDigit = 6
                ),
                StrategyStep(
                    titleEn = "2 · Follow the closed loop",
                    titleRo = "2 · Urmărește lanțul închis",
                    bodyEn = "Pick either alternating set of 4 cells around the blue loop — in BOTH cases, every column C1, C3, C6, and C7 gets exactly one 6!",
                    bodyRo = "Indiferent ce alternanță de 4 celule alegi de pe bucla albastră, FIECARE coloană C1, C3, C6 și C7 își primește câte un 6 chiar din aceste 4 rânduri!",
                    highlightRows = setOf(1, 3, 5, 7),
                    highlightCols = setOf(0, 2, 5, 6),
                    primaryCells = setOf(9, 11, 29, 32, 50, 51, 69, 63),
                    connectorPairs = listOf(
                        9 to 11, 11 to 29, 29 to 32, 32 to 50,
                        50 to 51, 51 to 69, 69 to 63, 63 to 9
                    ),
                    emphasizeDigit = 6
                ),
                StrategyStep(
                    titleEn = "3 · Eliminate 6 from other rows",
                    titleRo = "3 · Elimină 6 din celelalte rânduri",
                    bodyEn = "Because C3 and C6 already get their 6 from the loop, cross out 6 from R3C3 and R5C6!",
                    bodyRo = "Pentru că C3 și C6 își iau deja cifra 6 din buclă, taie 6 din R3C3 și R5C6!",
                    highlightCols = setOf(0, 2, 5, 6),
                    primaryCells = setOf(9, 11, 29, 32, 50, 51, 69, 63),
                    connectorPairs = listOf(
                        9 to 11, 11 to 29, 29 to 32, 32 to 50,
                        50 to 51, 51 to 69, 69 to 63, 63 to 9
                    ),
                    showEliminations = true,
                    emphasizeDigit = 6
                )
            )
        ),

        StrategyLesson(
            id = "xyz_wing",
            tier = StrategyTier.ADVANCED,
            legendMode = StrategyLegendMode.WING,
            focusDigit = 7,
            pivotCells = setOf(30),
            titleEn = "XYZ-Wing",
            titleRo = "XYZ-Wing",
            summaryEn = "A 3-candidate Pivot {1, 2, 7} sees two 2-candidate Wings {1, 7} and {2, 7}. One of those 3 cells is ALWAYS 7 — so delete 7 from any cell that sees ALL THREE at once.",
            summaryRo = "Un Pivot cu 3 note {1, 2, 7} vede două Aripi {1, 7} și {2, 7}. Una dintre cele 3 celule este MEREU 7 — deci elimină 7 din orice celulă care le vede pe TOATE TREI simultan.",
            whyItWorksEn = "Test all 3 possible values of Pivot R4C4:\n• If R4C4 = 1 → Wing 1 (R4C5) loses 1 → R4C5 = 7!\n• If R4C4 = 2 → Wing 2 (R7C4) loses 2 → R7C4 = 7!\n• If R4C4 = 7 → Pivot itself is 7!\nIn EVERY possible universe, one of {R4C4, R4C5, R7C4} is 7. Since R5C4 sees all three (same box + same column), R5C4 can NEVER be 7!",
            whyItWorksRo = "Testează toate cele 3 valori posibile ale Pivotului R4C4 (mov):\n• Dacă R4C4 = 1 ⇒ Aripa R4C5 pierde pe 1 ⇒ R4C5 = 7!\n• Dacă R4C4 = 2 ⇒ Aripa R7C4 pierde pe 2 ⇒ R7C4 = 7!\n• Dacă R4C4 = 7 ⇒ chiar Pivotul este 7!\nÎn TOATE cele 3 cazuri, o celulă din {R4C4, R4C5, R7C4} este 7. R5C4 le vede pe toate trei (același bloc + aceeași coloană), deci R5C4 NU poate fi 7!",
            tipEn = "Unlike XY-Wing, the elimination cell must ALSO see the Pivot (usually inside the Pivot's box!).",
            tipRo = "Spre deosebire de XY-Wing, celula eliminată trebuie să vadă ȘI Pivotul (de obicei în același bloc!).",
            board = boardWith(),
            notes = mapOf(
                30 to listOf(1, 2, 7), // R4C4 Pivot {X=1, Y=2, Z=7}
                31 to listOf(1, 7),    // R4C5 Wing 1 {X=1, Z=7} (same row & box!)
                57 to listOf(2, 7),    // R7C4 Wing 2 {Y=2, Z=7} (same col!)
                39 to listOf(4, 7)     // R5C4 sees Pivot (box+col), Wing 1 (box), Wing 2 (col)!
            ),
            focusCells = setOf(30, 31, 57),
            peerCells = setOf(30, 31, 57, 39),
            eliminateNotes = mapOf(39 to listOf(7)),
            steps = listOf(
                StrategyStep(
                    titleEn = "1 · Find Pivot {1,2,7} & Wings",
                    titleRo = "1 · Găsește Pivotul {1,2,7} și Aripile",
                    bodyEn = "Pivot R4C4 (purple) sees Wing 1 R4C5={1,7} (same box & row) and Wing 2 R7C4={2,7} (same column).",
                    bodyRo = "Pivotul R4C4 (mov) vede Aripa 1 R4C5={1,7} (bloc + rând) și Aripa 2 R7C4={2,7} (coloana C4).",
                    primaryCells = setOf(30),
                    secondaryCells = setOf(31, 57),
                    connectorPairs = listOf(30 to 31, 30 to 57),
                    emphasizeDigit = 7
                ),
                StrategyStep(
                    titleEn = "2 · Check all 3 cases",
                    titleRo = "2 · Verifică toate cele 3 cazuri",
                    bodyEn = "• R4C4 = 1 ⇒ R4C5 = 7\n• R4C4 = 2 ⇒ R7C4 = 7\n• R4C4 = 7 ⇒ R4C4 = 7\nIn ALL cases, 7 is locked in those 3 cells!",
                    bodyRo = "• R4C4 = 1 ⇒ R4C5 = 7\n• R4C4 = 2 ⇒ R7C4 = 7\n• R4C4 = 7 ⇒ R4C4 = 7\nÎn TOATE cazurile, cifra 7 e blocată în aceste 3 celule!",
                    highlightBoxes = setOf(4),
                    highlightCols = setOf(3),
                    primaryCells = setOf(30),
                    secondaryCells = setOf(31, 57),
                    connectorPairs = listOf(30 to 31, 30 to 57),
                    emphasizeDigit = 7
                ),
                StrategyStep(
                    titleEn = "3 · Eliminate 7 in R5C4",
                    titleRo = "3 · Elimină 7 din R5C4",
                    bodyEn = "R5C4 sees Pivot & Wing 1 (same Box 5) AND Wing 2 (same Column C4). Delete 7 from R5C4!",
                    bodyRo = "R5C4 vede Pivotul și Aripa 1 (blocul central) ȘI Aripa 2 (coloana C4). Elimină 7 din R5C4!",
                    primaryCells = setOf(30),
                    secondaryCells = setOf(31, 57),
                    connectorPairs = listOf(30 to 39, 31 to 39, 57 to 39),
                    showEliminations = true,
                    emphasizeDigit = 7
                )
            )
        )
    )
}

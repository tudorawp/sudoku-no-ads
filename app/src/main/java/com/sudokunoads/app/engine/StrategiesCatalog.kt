package com.sudokunoads.app.engine

import com.sudokunoads.app.model.StrategyLesson
import com.sudokunoads.app.model.StrategyTier

/**
 * Complete catalog of all 17 Sudoku strategies organized across Beginner (5),
 * Intermediate (7), and Advanced (5) tiers, with interactive mini-board lessons.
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
        // === BEGINNER (5) ===
        StrategyLesson(
            id = "last_free_cell",
            tier = StrategyTier.BEGINNER,
            titleEn = "Last Free Cell",
            titleRo = "Ultima celulă liberă",
            summaryEn = "When a row, column, or 3×3 box already has 8 filled digits, the last remaining empty cell must contain the single missing digit from 1–9.",
            summaryRo = "Când un rând, o coloană sau un bloc 3×3 are deja 8 cifre completate, ultima celulă goală trebuie să conțină singura cifră lipsă din 1–9.",
            tipEn = "Always scan rows, columns, and boxes that look nearly full first.",
            tipRo = "Verifică întâi rândurile, coloanele și blocurile aproape complete.",
            board = boardWith(
                27 to 4, 28 to 1, 29 to 7, 30 to 9, 31 to 2, 32 to 8, 34 to 6, 35 to 3
            ),
            peerCells = rowSet(3),
            targetCell = 33,
            targetValue = 5
        ),
        StrategyLesson(
            id = "last_possible_number",
            tier = StrategyTier.BEGINNER,
            titleEn = "Last Possible Number",
            titleRo = "Ultimul număr posibil",
            summaryEn = "Check all digits seen by one empty cell across its row, column, and box. If 8 different digits are already present, the 9th digit is forced.",
            summaryRo = "Verifică toate cifrele văzute de o celulă goală pe rând, coloană și bloc. Dacă apar deja 8 cifre diferite, a 9-a este forțată.",
            tipEn = "Combine the row, column, and box around an active cell mentally.",
            tipRo = "Combină mental cifrele de pe rând, coloană și bloc pentru celula selectată.",
            board = boardWith(
                36 to 1, 37 to 2, 38 to 3, 41 to 4,
                4 to 5, 13 to 6, 67 to 7,
                49 to 8
            ),
            peerCells = rowSet(4) + colSet(4) + boxSet(4),
            targetCell = 40,
            targetValue = 9
        ),
        StrategyLesson(
            id = "cross_hatching",
            tier = StrategyTier.BEGINNER,
            titleEn = "Cross Hatching",
            titleRo = "Încrucișare (Cross Hatching)",
            summaryEn = "Pick one digit (here, 7) and draw mental lines along the rows and columns where it already exists to cross out cells in a neighboring 3×3 box.",
            summaryRo = "Alege o cifră (aici 7) și trasează linii imaginare pe rândurile și coloanele unde există deja pentru a elimina pozițiile dintr-un bloc 3×3.",
            tipEn = "Work through digits 1 to 9 one by one — it builds fast rhythm.",
            tipRo = "Parcurge cifrele de la 1 la 9 pe rând pentru un ritm rapid.",
            board = boardWith(
                2 to 7, 15 to 7, 36 to 7, 65 to 7,
                32 to 4, 33 to 1, 41 to 8, 42 to 6, 50 to 2, 51 to 3
            ),
            peerCells = rowSet(1) + rowSet(4) + colSet(2) + boxSet(4),
            focusCells = setOf(2, 15, 36, 65),
            targetCell = 39,
            targetValue = 7
        ),
        StrategyLesson(
            id = "naked_single",
            tier = StrategyTier.BEGINNER,
            titleEn = "Naked Single",
            titleRo = "Candidat unic",
            summaryEn = "Once you write pencil marks (notes), a cell with only one single candidate left inside it must take that value immediately.",
            summaryRo = "După ce notezi candidații (creion), orice celulă care mai are o singură cifră candidată trebuie completată cu acea valoare.",
            tipEn = "Use Fast Pencil to spot Naked Singles immediately.",
            tipRo = "Folosește Fast Pencil pentru a observa instant candidații unici.",
            board = boardWith(
                0 to 2, 1 to 5, 2 to 8, 9 to 6, 10 to 9, 18 to 1, 20 to 4, 15 to 3
            ),
            peerCells = boxSet(0) + rowSet(1),
            notes = mapOf(
                11 to listOf(7),
                19 to listOf(3, 7)
            ),
            targetCell = 11,
            targetValue = 7
        ),
        StrategyLesson(
            id = "hidden_single",
            tier = StrategyTier.BEGINNER,
            titleEn = "Hidden Single",
            titleRo = "Ascuns unic",
            summaryEn = "Even when a cell lists several notes, if one of those digits appears nowhere else in its row, column, or box, that digit belongs there.",
            summaryRo = "Chiar dacă o celulă are mai mulți candidați, dacă o cifră apare doar în ea pe rând, coloană sau bloc, atunci cifra merge sigur acolo.",
            tipEn = "Toggle Highlight Same Numbers or scan candidate counts per unit.",
            tipRo = "Urmărește unde mai încape fiecare cifră în cadrul unui bloc.",
            board = boardWith(
                0 to 5, 1 to 2, 2 to 9, 9 to 1, 18 to 8
            ),
            peerCells = boxSet(0),
            notes = mapOf(
                10 to listOf(3, 4, 7),
                11 to listOf(4, 6, 7),
                19 to listOf(3, 4),
                20 to listOf(3, 6, 7)
            ),
            focusCells = setOf(10, 11, 19, 20),
            targetCell = 11,
            targetValue = 6
        ),

        // === INTERMEDIATE (7) ===
        StrategyLesson(
            id = "naked_pair",
            tier = StrategyTier.INTERMEDIATE,
            titleEn = "Naked Pair",
            titleRo = "Pereche liberă (Naked Pair)",
            summaryEn = "When two cells in the same row, column, or box have the exact same two candidates {2, 8}, those two digits are locked between them and can be removed from every other cell in that unit.",
            summaryRo = "Când două celule din același grup au exact aceiași doi candidați {2, 8}, cifrele sunt blocate în ele și se pot elimina din restul grupului.",
            tipEn = "Spot matching tiny pairs — they often unlock singles right away.",
            tipRo = "Perechile identice deblochează adesea candidați unici.",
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
            )
        ),
        StrategyLesson(
            id = "locked_candidates",
            tier = StrategyTier.INTERMEDIATE,
            titleEn = "Locked Candidates",
            titleRo = "Candidați blocați",
            summaryEn = "If all candidates for a digit (like 4) inside a 3×3 box line up in a single row (or column), you can eliminate 4 from the rest of that row (or column) outside the box.",
            summaryRo = "Dacă toți candidații unei cifre (ex. 4) într-un bloc 3×3 se află pe un singur rând sau coloană, elimină 4 din restul acelui rând/coloană.",
            tipEn = "Works in reverse too (Box-Line Reduction).",
            tipRo = "Funcționează și invers: din rând/coloană către bloc.",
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
            )
        ),
        StrategyLesson(
            id = "hidden_pair",
            tier = StrategyTier.INTERMEDIATE,
            titleEn = "Hidden Pair",
            titleRo = "Pereche ascunsă (Hidden Pair)",
            summaryEn = "If two digits (e.g. 5 and 9) can only appear in the exact same two cells of a unit, remove all other candidates from those two cells.",
            summaryRo = "Dacă două cifre (ex. 5 și 9) apar doar în aceleași două celule ale unui grup, elimină toți ceilalți candidați din acele celule.",
            tipEn = "Harder to see than Naked Pairs — count where each digit appears.",
            tipRo = "Numără de câte ori apare fiecare candidat în grup.",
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
            )
        ),
        StrategyLesson(
            id = "naked_triple",
            tier = StrategyTier.INTERMEDIATE,
            titleEn = "Naked Triple",
            titleRo = "Triplet liber (Naked Triple)",
            summaryEn = "Three cells in a unit whose combined candidates contain only three digits total (e.g. {1,4}, {4,7}, {1,7}) lock those 3 digits, removing them from all other cells in the unit.",
            summaryRo = "Trei celule dintr-un grup ale căror note combinate conțin doar 3 cifre ({1,4}, {4,7}, {1,7}) blochează acele cifre, eliminându-le din rest.",
            tipEn = "Each cell doesn't need all 3 candidates — only the union counts!",
            tipRo = "Nu trebuie ca fiecare celulă să aibă toate 3 cifrele; doar reuniunea contează.",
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
            )
        ),
        StrategyLesson(
            id = "hidden_triple",
            tier = StrategyTier.INTERMEDIATE,
            titleEn = "Hidden Triple",
            titleRo = "Triplet ascuns (Hidden Triple)",
            summaryEn = "When three digits only appear inside the same three cells of a unit, all extra candidates in those three cells can be erased safely.",
            summaryRo = "Când trei cifre apar doar în aceleași trei celule ale unui grup, toți ceilalți candidați din acele celule se pot șterge.",
            tipEn = "Look for 3 digits that each occur only 2 or 3 times in a row/col/box.",
            tipRo = "Caută 3 cifre care apar doar de 2–3 ori într-un grup.",
            board = boardWith(54 to 9, 55 to 8),
            peerCells = rowSet(6),
            notes = mapOf(
                56 to listOf(1, 2, 4, 5),
                57 to listOf(2, 4, 6),
                58 to listOf(1, 3, 6),
                59 to listOf(3, 6, 7),
                60 to listOf(1, 4, 5, 7)
            ),
            focusCells = setOf(56, 57, 60),
            eliminateNotes = mapOf(
                56 to listOf(1, 2),
                57 to listOf(2, 6),
                60 to listOf(1, 7)
            )
        ),
        StrategyLesson(
            id = "naked_quadruple",
            tier = StrategyTier.INTERMEDIATE,
            titleEn = "Naked Quadruple",
            titleRo = "Cvadruplet liber (Naked Quad)",
            summaryEn = "Four cells in a unit whose combined candidates contain strictly four digits eliminate those four digits from the remaining cells in that unit.",
            summaryRo = "Patru celule ale căror note combinate conțin exact patru cifre elimină acele patru cifre din restul celulelor grupului.",
            tipEn = "Great when a unit has 5–6 empty cells left.",
            tipRo = "Util când un grup mai are 5–6 celule goale.",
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
            )
        ),
        StrategyLesson(
            id = "hidden_quadruple",
            tier = StrategyTier.INTERMEDIATE,
            titleEn = "Hidden Quadruple",
            titleRo = "Cvadruplet ascuns (Hidden Quad)",
            summaryEn = "The dual of a Naked Quad: four digits confined strictly to four cells in a unit let you strip every other candidate from those four cells.",
            summaryRo = "Dualul cvadrupletului liber: patru cifre blocate în patru celule îți permit să ștergi ceilalți candidați din acele celule.",
            tipEn = "Often easiest to notice by finding the complementary Naked Pair/Triple!",
            tipRo = "Adesea e mai ușor să observi complementul său (pereche/triplet liber).",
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
            )
        ),

        // === ADVANCED (5) ===
        StrategyLesson(
            id = "xy_wing",
            tier = StrategyTier.ADVANCED,
            titleEn = "XY-Wing",
            titleRo = "XY-Wing",
            summaryEn = "A pivot cell {X,Y} sees two wing cells {X,Z} and {Y,Z}. Regardless of whether the pivot is X or Y, one wing must be Z — so eliminate Z from any cell seeing BOTH wings.",
            summaryRo = "O celulă pivot {X,Y} vede două aripi {X,Z} și {Y,Z}. Indiferent dacă pivotul e X sau Y, una din aripi devine Z — elimină Z din celulele care văd ambele aripi.",
            tipEn = "Look for bi-value cells (exactly 2 notes) forming an L-shape.",
            tipRo = "Caută celule cu exact 2 candidați care formează un L.",
            board = boardWith(),
            notes = mapOf(
                10 to listOf(1, 2), // pivot {X=1, Y=2}
                15 to listOf(1, 9), // wing A {X=1, Z=9}
                37 to listOf(2, 9), // wing B {Y=2, Z=9}
                42 to listOf(3, 9)  // sees both 15 and 37!
            ),
            focusCells = setOf(10, 15, 37),
            peerCells = setOf(10, 15, 37, 42),
            eliminateNotes = mapOf(42 to listOf(9))
        ),
        StrategyLesson(
            id = "x_wing",
            tier = StrategyTier.ADVANCED,
            titleEn = "X-Wing",
            titleRo = "X-Wing",
            summaryEn = "When a digit has exactly 2 candidate spots in each of 2 rows and they align on the same 2 columns, that digit must sit on one diagonal pair — remove it from the rest of those 2 columns.",
            summaryRo = "Când o cifră are exact 2 poziții pe 2 rânduri diferite, aliniate pe aceleași 2 coloane, elimină cifra din restul celor 2 coloane.",
            tipEn = "Highlight one digit at a time to spot clean rectangles.",
            tipRo = "Evidențiază pe rând câte o cifră pentru a vedea dreptunghiuri.",
            board = boardWith(),
            notes = mapOf(
                11 to listOf(4, 7),
                15 to listOf(4, 8),
                56 to listOf(4, 5),
                60 to listOf(4, 9),
                29 to listOf(3, 4),
                42 to listOf(2, 4)
            ),
            peerCells = colSet(2) + colSet(6),
            focusCells = setOf(11, 15, 56, 60),
            eliminateNotes = mapOf(
                29 to listOf(4),
                42 to listOf(4)
            )
        ),
        StrategyLesson(
            id = "swordfish",
            tier = StrategyTier.ADVANCED,
            titleEn = "Swordfish",
            titleRo = "Swordfish",
            summaryEn = "The 3×3 extension of X-Wing: 3 rows where a digit appears only within the same 3 columns force that digit into those intersections — eliminate it elsewhere in those 3 columns.",
            summaryRo = "Extensia 3×3 a tehnicii X-Wing: 3 rânduri unde o cifră apare doar în aceleași 3 coloane elimină cifra din restul coloanelor.",
            tipEn = "Each row needs 2 or 3 spots, as long as all spots fit inside 3 columns.",
            tipRo = "Fiecare rând poate avea 2 sau 3 poziții în cadrul celor 3 coloane.",
            board = boardWith(),
            notes = mapOf(
                10 to listOf(5, 7), 13 to listOf(5, 8),
                31 to listOf(5, 2), 34 to listOf(5, 9),
                64 to listOf(5, 1), 70 to listOf(5, 3),
                46 to listOf(4, 5), 52 to listOf(5, 6)
            ),
            peerCells = colSet(1) + colSet(4) + colSet(7),
            focusCells = setOf(10, 13, 31, 34, 64, 70),
            eliminateNotes = mapOf(
                46 to listOf(5),
                52 to listOf(5)
            )
        ),
        StrategyLesson(
            id = "jellyfish",
            tier = StrategyTier.ADVANCED,
            titleEn = "Jellyfish",
            titleRo = "Jellyfish",
            summaryEn = "The 4×4 fish pattern: if a digit in 4 rows is restricted exclusively to 4 columns, it can be eliminated from all other rows inside those 4 columns.",
            summaryRo = "Modelul 4×4: dacă o cifră pe 4 rânduri este limitată exclusiv la 4 coloane, ea poate fi eliminată din celelalte rânduri ale celor 4 coloane.",
            tipEn = "Rare but decisive in Extreme puzzles.",
            tipRo = "Rar întâlnit, dar decisiv în puzzle-urile Extreme.",
            board = boardWith(),
            notes = mapOf(
                9 to listOf(6, 2), 11 to listOf(6, 4),
                29 to listOf(6, 3), 32 to listOf(6, 8),
                48 to listOf(6, 1), 50 to listOf(6, 5),
                63 to listOf(6, 7), 69 to listOf(6, 9),
                20 to listOf(6, 9), 41 to listOf(6, 4)
            ),
            peerCells = colSet(0) + colSet(2) + colSet(5) + colSet(6),
            focusCells = setOf(9, 11, 29, 32, 48, 50, 63, 69),
            eliminateNotes = mapOf(
                20 to listOf(6),
                41 to listOf(6)
            )
        ),
        StrategyLesson(
            id = "xyz_wing",
            tier = StrategyTier.ADVANCED,
            titleEn = "XYZ-Wing",
            titleRo = "XYZ-Wing",
            summaryEn = "A tri-value pivot {X,Y,Z} sees two bi-value wings {X,Z} and {Y,Z}. One of those 3 cells must be Z, so eliminate Z from any cell seeing ALL THREE cells.",
            summaryRo = "Un pivot cu 3 candidați {X,Y,Z} vede două aripi {X,Z} și {Y,Z}. Una dintre ele va fi sigur Z, deci elimină Z din orice celulă care le vede pe toate trei.",
            tipEn = "Eliminations always lie in the same box as the pivot and one wing.",
            tipRo = "Eliminările se află mereu în blocul pivotului și al uneia dintre aripi.",
            board = boardWith(),
            notes = mapOf(
                30 to listOf(1, 2, 7), // pivot
                31 to listOf(1, 7),    // wing 1 (same box + row)
                57 to listOf(2, 7),    // wing 2 (same col)
                39 to listOf(4, 7)     // sees pivot (box+col), wing 1 (box), wing 2 (col)!
            ),
            peerCells = setOf(30, 31, 57, 39),
            focusCells = setOf(30, 31, 57),
            eliminateNotes = mapOf(39 to listOf(7))
        )
    )
}

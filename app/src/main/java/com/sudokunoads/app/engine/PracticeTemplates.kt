package com.sudokunoads.app.engine

/** Verified real unique-solution 9x9 Sudoku practice templates for all 17 strategies. */
internal data class PracticeTemplate(
    val strategyId: String,
    val isPlacement: Boolean,
    val boardStr: String,
    val solutionStr: String,
    val targetCell: Int? = null,
    val targetValue: Int? = null,
    val pivotCell: Int? = null,
    val patternCells: Set<Int> = emptySet(),
    val focusDigit: Int? = null,
    val patternDigits: Set<Int> = emptySet(),
    val eliminations: Map<Int, Set<Int>> = emptyMap(),
    val unitHintType: String = "", // row, col, box
    val unitHintIndex: Int = -1
)

internal object PracticeTemplates {
    val all: List<PracticeTemplate> = listOf(
        PracticeTemplate(
            strategyId = "cross_hatching",
            isPlacement = true,
            boardStr = "000400500400900037609050000000700006001000000000502010100006004070800300020000079",
            solutionStr = "782463591415928637639157248358714926241639785967582413193276854574891362826345179",
            targetCell = 7,
            targetValue = 9,
            unitHintType = "box",
            unitHintIndex = 2
        ),
        PracticeTemplate(
            strategyId = "hidden_pair",
            isPlacement = false,
            boardStr = "400000805030000000000700000020000060000080400040010000000603070503201000104000000",
            solutionStr = "417369825632158947958724316825437169791586432346912758289643571573291684164875293",
            patternCells = setOf(41, 50),
            patternDigits = setOf(2, 6),
            eliminations = mapOf(41 to setOf(5, 7, 9), 50 to setOf(5, 7, 9)),
            unitHintType = "",
            unitHintIndex = -1
        ),
        PracticeTemplate(
            strategyId = "hidden_quadruple",
            isPlacement = false,
            boardStr = "200050409560080000004010500000531706006000305053600000385100624000865937679243851",
            solutionStr = "218356479567984213934712568842531796196427385753698142385179624421865937679243851",
            patternCells = setOf(12, 14, 15, 17),
            patternDigits = setOf(2, 3, 4, 9),
            eliminations = mapOf(12 to setOf(7), 14 to setOf(7), 15 to setOf(1)),
            unitHintType = "",
            unitHintIndex = -1
        ),
        PracticeTemplate(
            strategyId = "hidden_single",
            isPlacement = true,
            boardStr = "000003100100000020059000004005029000094700002000000500006400300000002006070050018",
            solutionStr = "647293185138547629259168734815629473394715862762834591926481357581372946473956218",
            targetCell = 41,
            targetValue = 5,
            unitHintType = "box",
            unitHintIndex = 4
        ),
        PracticeTemplate(
            strategyId = "hidden_triple",
            isPlacement = false,
            boardStr = "400000805030000000000700000020000060000080400040010000000603070503201000104000000",
            solutionStr = "417369825632158947958724316825437169791586432346912758289643571573291684164875293",
            patternCells = setOf(58, 60, 62),
            patternDigits = setOf(1, 4, 5),
            eliminations = mapOf(58 to setOf(9), 60 to setOf(2, 9), 62 to setOf(2, 8, 9)),
            unitHintType = "",
            unitHintIndex = -1
        ),
        PracticeTemplate(
            strategyId = "jellyfish",
            isPlacement = false,
            boardStr = "100500042000000900005000068002056000500000020640283070730000000920000407050010203",
            solutionStr = "193568742864172935275349168312756894587491326649283571731824659928635417456917283",
            patternCells = setOf(1, 2, 4, 10, 11, 12, 13, 65, 66, 67, 74, 75),
            focusDigit = 6,
            patternDigits = setOf(6),
            eliminations = mapOf(56 to setOf(6), 57 to setOf(6), 58 to setOf(6)),
            unitHintType = "",
            unitHintIndex = -1
        ),
        PracticeTemplate(
            strategyId = "last_free_cell",
            isPlacement = true,
            boardStr = "784030910350410867012070045948207153507390486100548270090700024073126598205980731",
            solutionStr = "784635912359412867612879345948267153527391486136548279891753624473126598265984731",
            targetCell = 31,
            targetValue = 6,
            unitHintType = "row",
            unitHintIndex = 3
        ),
        PracticeTemplate(
            strategyId = "last_possible_number",
            isPlacement = true,
            boardStr = "300645007579812040046709105195003782732001064604527319260054038450390071903078056",
            solutionStr = "321645897579812643846739125195463782732981564684527319267154938458396271913278456",
            targetCell = 40,
            targetValue = 8,
            unitHintType = "",
            unitHintIndex = -1
        ),
        PracticeTemplate(
            strategyId = "locked_candidates",
            isPlacement = false,
            boardStr = "400000805030000000000700000020000060000080400040010000000603070503201000104000000",
            solutionStr = "417369825632158947958724316825437169791586432346912758289643571573291684164875293",
            patternCells = setOf(15, 17),
            focusDigit = 7,
            patternDigits = setOf(7),
            eliminations = mapOf(9 to setOf(7), 11 to setOf(7)),
            unitHintType = "row",
            unitHintIndex = 1
        ),
        PracticeTemplate(
            strategyId = "naked_pair",
            isPlacement = false,
            boardStr = "010000090800039000947508300004721005000654000000893200001000000000080400070002056",
            solutionStr = "613247598852139764947568312394721685728654139165893247581476923236985471479312856",
            patternCells = setOf(46, 47),
            patternDigits = setOf(5, 6),
            eliminations = mapOf(45 to setOf(5, 6), 52 to setOf(6)),
            unitHintType = "",
            unitHintIndex = -1
        ),
        PracticeTemplate(
            strategyId = "naked_quadruple",
            isPlacement = false,
            boardStr = "100000569492056108056109240009640801064010000218035604040500016905061402621000005",
            solutionStr = "187423569492756138356189247539647821764218953218935674843592716975361482621874395",
            patternCells = setOf(16, 52, 70, 79),
            patternDigits = setOf(3, 7, 8, 9),
            eliminations = mapOf(34 to setOf(3, 7), 43 to setOf(3, 7, 9)),
            unitHintType = "",
            unitHintIndex = -1
        ),
        PracticeTemplate(
            strategyId = "naked_single",
            isPlacement = true,
            boardStr = "007030000300800000860097300605001800043700000000900000009020005200108040000060082",
            solutionStr = "517634298392815674864297351675341829943782516128956437789423165256178943431569782",
            targetCell = 31,
            targetValue = 4,
            unitHintType = "",
            unitHintIndex = -1
        ),
        PracticeTemplate(
            strategyId = "naked_triple",
            isPlacement = false,
            boardStr = "400000805030000000000700000020000060000080400040010000000603070503201000104000000",
            solutionStr = "417369825632158947958724316825437169791586432346912758289643571573291684164875293",
            patternCells = setOf(54, 55, 56),
            patternDigits = setOf(2, 8, 9),
            eliminations = mapOf(58 to setOf(9), 60 to setOf(2, 9), 62 to setOf(2, 8, 9)),
            unitHintType = "",
            unitHintIndex = -1
        ),
        PracticeTemplate(
            strategyId = "swordfish",
            isPlacement = false,
            boardStr = "000000080080009074405800000010070020003092800060100090020080160000000900036050048",
            solutionStr = "691734582382519674475826319519378426743692851268145793927483165854261937136957248",
            patternCells = setOf(27, 29, 54, 56, 57, 72, 75),
            focusDigit = 9,
            patternDigits = setOf(9),
            eliminations = mapOf(0 to setOf(9), 2 to setOf(9)),
            unitHintType = "",
            unitHintIndex = -1
        ),
        PracticeTemplate(
            strategyId = "x_wing",
            isPlacement = false,
            boardStr = "100000569492056108056109240009640801064010000218035604040500016905061402621000005",
            solutionStr = "187423569492756138356189247539647821764218953218935674843592716975361482621874395",
            patternCells = setOf(12, 16, 48, 52),
            focusDigit = 7,
            patternDigits = setOf(7),
            eliminations = mapOf(3 to setOf(7), 39 to setOf(7), 66 to setOf(7), 75 to setOf(7), 34 to setOf(7), 43 to setOf(7), 70 to setOf(7), 79 to setOf(7)),
            unitHintType = "",
            unitHintIndex = -1
        ),
        PracticeTemplate(
            strategyId = "xy_wing",
            isPlacement = false,
            boardStr = "200050409560080000004010500000531706006000305053600000385100624000865937679243851",
            solutionStr = "218356479567984213934712568842531796196427385753698142385179624421865937679243851",
            pivotCell = 1,
            patternCells = setOf(1, 11, 3),
            focusDigit = 7,
            patternDigits = setOf(7),
            eliminations = mapOf(2 to setOf(7), 12 to setOf(7), 14 to setOf(7)),
            unitHintType = "",
            unitHintIndex = -1
        ),
        PracticeTemplate(
            strategyId = "xyz_wing",
            isPlacement = false,
            boardStr = "100000569492056108056109240009640801064010000218035604040500016905061402621000005",
            solutionStr = "187423569492756138356189247539647821764218953218935674843592716975361482621874395",
            pivotCell = 42,
            patternCells = setOf(42, 44, 52),
            focusDigit = 7,
            patternDigits = setOf(7),
            eliminations = mapOf(34 to setOf(7), 43 to setOf(7)),
            unitHintType = "",
            unitHintIndex = -1
        ),
    )
    val byId: Map<String, PracticeTemplate> = all.associateBy { it.strategyId }
}

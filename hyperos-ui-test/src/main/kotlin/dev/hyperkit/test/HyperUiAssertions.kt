package dev.hyperkit.test

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue

/** Asserts that two Compose nodes do not overlap in root bounds. */
fun SemanticsNodeInteraction.assertNoOverlapWith(
    other: SemanticsNodeInteraction,
    minGap: Dp = 0.dp,
    label: String = "nodes",
) {
    val a = getUnclippedBoundsInRoot()
    val b = other.getUnclippedBoundsInRoot()
    val separatedHorizontally = a.right + minGap <= b.left || b.right + minGap <= a.left
    val separatedVertically = a.bottom + minGap <= b.top || b.bottom + minGap <= a.top
    assertTrue(
        "Expected $label not to overlap (minGap=$minGap). A=$a, B=$b",
        separatedHorizontally || separatedVertically,
    )
}

/** Asserts adjacent horizontal action buttons (such as paired top-bar buttons) maintain [minGap]. */
fun assertHorizontalRowSpaced(
    nodes: List<SemanticsNodeInteraction>,
    minGap: Dp = 7.dp,
) {
    val sorted = nodes.map { it.getUnclippedBoundsInRoot() }.sortedBy { it.left }
    for (i in 0 until sorted.lastIndex) {
        val gap = sorted[i + 1].left - sorted[i].right
        assertTrue(
            "Expected horizontal gap >= $minGap between button $i and ${i + 1}, got $gap (left=${sorted[i]}, right=${sorted[i + 1]})",
            gap >= minGap,
        )
    }
}

/** Check the actual Text layout, including clipping that maxLines alone would hide. */
fun SemanticsNodeInteraction.assertSingleLineLabel() {
    val layouts = mutableListOf<TextLayoutResult>()
    performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
    assertTrue("Expected one measured label", layouts.size == 1)
    val layout = layouts.single()
    // BasicText may report the full available paragraph width for a wrap-content label.
    // Compare the drawn line to its measured box, ignoring unused paragraph space.
    val width = layout.getLineRight(0) - layout.getLineLeft(0)
    assertTrue(
        "Label did not fit on one line: ${layout.layoutInput.text.text}, lines=${layout.lineCount}, " +
            "box=${layout.size}, paragraph=${layout.multiParagraph.width}x${layout.multiParagraph.height}, " +
            "lineWidth=${layout.getLineRight(0) - layout.getLineLeft(0)}, ellipsis=${layout.isLineEllipsized(0)}",
        layout.lineCount == 1 && !layout.multiParagraph.didExceedMaxLines &&
            !layout.isLineEllipsized(0) && width <= layout.size.width + 0.5f &&
            layout.multiParagraph.height <= layout.size.height + 0.5f,
    )
}

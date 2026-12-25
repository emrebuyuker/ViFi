package com.salticusteam.vifi.core.designsystem.math

import com.salticusteam.vifi.core.util.LatexCompatibility
import com.salticusteam.vifi.core.util.MathRun
import com.salticusteam.vifi.core.util.MathTextTokenizer

// Added in 4.2.0 — the measured size of a typeset formula in pixels (baseline at [ascent] from the top).
internal interface MathBox {
    val width: Float
    val ascent: Float
    val descent: Float
}

internal val MathBox.height: Float get() = ascent + descent

// Added in 4.2.0 — a formula box drawn at [scale] (1 unless it had to shrink to fit its line).
internal data class ScaledBox(val box: MathBox, val scale: Float) {
    val width: Float get() = box.width * scale
    val ascent: Float get() = box.ascent * scale
    val descent: Float get() = box.descent * scale
}

// Added in 4.2.0 — how one formula is drawn in a line of a given width (iOS `FormulaText.wrappingMath`).
internal sealed interface FormulaPlan {
    /** One box (shrunk to the line when it is wider and cannot break). */
    data class Whole(val box: ScaledBox) : FormulaPlan

    /** The formula's [MathLineBreaker] pieces, joined by text spaces, each shrunk to the line if still wider. */
    data class Pieces(val boxes: List<ScaledBox>) : FormulaPlan

    /** The formula could not be typeset: its source shown as plain text (`$…$` / `$$…$$`). */
    data class Source(val text: String) : FormulaPlan
}

// Added in 4.2.0 — chooses a [FormulaPlan]; pure, the typesetter is injected so the fall-back paths are JVM-testable.
internal object FormulaPlanner {

    /**
     * Plans [source] for a line [lineWidthPx] wide ([Float.POSITIVE_INFINITY] = no limit). [LatexCompatibility] runs
     * first; [typeset] gets the normalized LaTeX and returns `null` for anything it cannot draw (parse error, crash,
     * zero width), in which case the plan is the `$…$` source text — never an exception.
     */
    fun plan(
        source: String,
        display: Boolean,
        lineWidthPx: Float,
        typeset: (String) -> MathBox?,
    ): FormulaPlan {
        val latex = LatexCompatibility.normalize(source)
        val whole = safeTypeset(latex, typeset) ?: return FormulaPlan.Source(sourceText(latex, display))
        if (whole.width <= lineWidthPx) return FormulaPlan.Whole(ScaledBox(whole, 1f))

        val pieces = MathLineBreaker.pieces(latex)
        val boxes = if (pieces.size > 1) pieces.map { safeTypeset(it, typeset) } else emptyList()
        if (boxes.isEmpty() || boxes.any { it == null }) {
            return FormulaPlan.Whole(ScaledBox(whole, fitScale(whole.width, lineWidthPx)))
        }
        return FormulaPlan.Pieces(boxes.map { box -> ScaledBox(box!!, fitScale(box.width, lineWidthPx)) })
    }

    fun sourceText(latex: String, display: Boolean): String = if (display) "\$\$" + latex + "\$\$" else "\$" + latex + "\$"

    private fun fitScale(width: Float, lineWidthPx: Float): Float =
        if (width > lineWidthPx && lineWidthPx > 0f) lineWidthPx / width else 1f

    private fun safeTypeset(latex: String, typeset: (String) -> MathBox?): MathBox? {
        val box = try {
            typeset(latex)
        } catch (error: Exception) {
            null
        }
        return box?.takeIf { it.width > 0f && it.width.isFinite() && it.height > 0f && it.height.isFinite() }
    }
}

// Added in 4.2.0 — one part of a paragraph: text of one Markdown style or an inline formula.
internal sealed interface ParagraphPart {
    /** Text whose Markdown is already parsed ([span] carries the styles, its text no markers). */
    data class Text(val span: MarkdownSpan) : ParagraphPart {
        constructor(text: String) : this(MarkdownSpan(text))

        val text: String get() = span.text
    }
    data class Inline(val latex: String) : ParagraphPart
}

// Added in 4.2.0 — a block of question text: a paragraph (text with inline formulas) or a display formula.
internal sealed interface RichBlock {
    data class Paragraph(val parts: List<ParagraphPart>) : RichBlock
    data class Display(val latex: String) : RichBlock
}

// Added in 4.2.0 — splits a question's text into blocks (iOS `FormulaText.views(for:)` grouping).
internal object RichBlocks {

    /** Stands for a formula while the Markdown around it is parsed (private use: a word character to Markdown). */
    private const val FORMULA_PLACEHOLDER = '\uE000'

    /** A backtick that is not escaped already. */
    private val BACKTICK = Regex("""(?<!\\)`""")

    /**
     * Paragraphs between display formulas. The Markdown is parsed over the whole text, each formula standing in as one
     * character, so emphasis that opens before a formula and closes after it (`**m$^3$**`) is applied, not printed
     * (4.3.0, iOS `FormulaText.pieces`). Newlines at the very start or end of a paragraph are layout around a
     * display formula, not content, and a paragraph left blank (no inline formula, only whitespace) is dropped.
     */
    fun build(text: String): List<RichBlock> {
        val blocks = mutableListOf<RichBlock>()
        var parts = mutableListOf<ParagraphPart>()

        fun flush() {
            val trimmed = trimNewlines(parts)
            val isBlank = trimmed.none { it is ParagraphPart.Inline } &&
                trimmed.all { (it as? ParagraphPart.Text)?.text?.isBlank() != false }
            if (!isBlank) blocks += RichBlock.Paragraph(trimmed)
            parts = mutableListOf()
        }

        val source = StringBuilder()
        val formulas = ArrayDeque<MathRun>()
        for (run in MathTextTokenizer.tokenize(text.filter { it != FORMULA_PLACEHOLDER })) {
            if (run is MathRun.Text) {
                source.append(escapingStrayBacktick(run.text))
            } else {
                source.append(FORMULA_PLACEHOLDER)
                formulas += run
            }
        }
        for (span in MarkdownInline.parse(source.toString())) {
            span.text.split(FORMULA_PLACEHOLDER).forEachIndexed { index, piece ->
                if (index > 0) {
                    when (val formula = formulas.removeFirst()) {
                        is MathRun.InlineMath -> parts += ParagraphPart.Inline(formula.latex)
                        is MathRun.DisplayMath -> {
                            flush()
                            blocks += RichBlock.Display(formula.latex)
                        }
                        is MathRun.Text -> Unit // only formulas are queued
                    }
                }
                if (piece.isNotEmpty()) parts += ParagraphPart.Text(span.copy(text = piece))
            }
        }
        flush()
        return blocks
    }

    /** A lone backtick between two formulas is a stray apostrophe ("$H_2$`ye"), not code that runs on past them. */
    private fun escapingStrayBacktick(text: String): String =
        if (BACKTICK.findAll(text).count() % 2 == 0) text else BACKTICK.replace(text) { "\\`" }

    private fun isNewline(char: Char): Boolean = char == '\n' || char == '\r' || char == ' ' || char == ' '

    private fun trimNewlines(parts: List<ParagraphPart>): List<ParagraphPart> {
        val result = parts.toMutableList()
        while (true) {
            val first = result.firstOrNull() as? ParagraphPart.Text ?: break
            val trimmed = first.text.trimStart(::isNewline)
            if (trimmed.isEmpty()) result.removeAt(0) else {
                result[0] = ParagraphPart.Text(first.span.copy(text = trimmed))
                break
            }
        }
        while (true) {
            val last = result.lastOrNull() as? ParagraphPart.Text ?: break
            val trimmed = last.text.trimEnd(::isNewline)
            if (trimmed.isEmpty()) result.removeAt(result.lastIndex) else {
                result[result.lastIndex] = ParagraphPart.Text(last.span.copy(text = trimmed))
                break
            }
        }
        return result
    }
}

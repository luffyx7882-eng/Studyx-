package com.example.data.repository

/**
 * Normalizes AI replies and generated study content into crisp, human-readable text
 * free of Markdown syntax (#, **, ```), LaTeX commands (\frac, \times, $...$), or code formatting.
 */
object ReadableStudyFormatter {

    private val FENCE_START_REGEX = Regex("(?m)^\\s*```[a-zA-Z0-9_-]*\\s*$")
    private val FENCE_END_REGEX = Regex("(?m)^\\s*```\\s*$")
    private val HEADING_REGEX = Regex("(?m)^\\s{0,3}#{1,6}\\s+(.+)$")
    private val BULLET_REGEX = Regex("(?m)^(\\s*)[-*+]\\s+")
    private val BOLD_ASTERISK_REGEX = Regex("\\*\\*([^\\n*]+?)\\*\\*")
    private val BOLD_UNDER_REGEX = Regex("__([^\\n_]+?)__")
    private val ITALIC_ASTERISK_REGEX = Regex("(?<![\\w*])\\*([^\\s*][^\\n*]*?[^\\s*])\\*(?![\\w*])")
    private val INLINE_CODE_REGEX = Regex("`([^`\\n]+)`")
    private val LATEX_FRAC_REGEX = Regex("\\\\(?:d|t)?frac\\{((?:[^{}]|\\{[^{}]*\\})+)\\}\\{((?:[^{}]|\\{[^{}]*\\})+)\\}")
    private val LATEX_SQRT_REGEX = Regex("\\\\sqrt\\{((?:[^{}]|\\{[^{}]*\\})+)\\}")
    private val LATEX_TEXT_WRAP_REGEX = Regex("\\\\(?:text|mathrm|mathbf|mathit|operatorname|boldsymbol)\\{([^{}]+)\\}")
    private val LATEX_DISPLAY_MATH_REGEX = Regex("\\$\\$([\\s\\S]*?)\\$\\$")
    private val LATEX_BRACKET_MATH_REGEX = Regex("\\\\\\[([\\s\\S]*?)\\\\\\]")
    private val LATEX_PAREN_MATH_REGEX = Regex("\\\\\\(([\\s\\S]*?)\\\\\\)")
    private val INLINE_DOLLAR_MATH_REGEX = Regex("(?<!\\\\)\\$([^$\\n]{1,120})\\$")
    private val MULTI_BLANK_LINES = Regex("\\n{3,}")

    private val LATEX_SYMBOLS = listOf(
        "\\\\times" to "×",
        "\\\\cdot" to "·",
        "\\\\div" to "÷",
        "\\\\pm" to "±",
        "\\\\mp" to "∓",
        "\\\\neq" to "≠",
        "\\\\ne\\b" to "≠",
        "\\\\leq" to "≤",
        "\\\\le\\b" to "≤",
        "\\\\geq" to "≥",
        "\\\\ge\\b" to "≥",
        "\\\\approx" to "≈",
        "\\\\equiv" to "≡",
        "\\\\propto" to "∝",
        "\\\\infty" to "∞",
        "\\\\degree" to "°",
        "\\^\\{\\\\circ\\}" to "°",
        "\\^\\\\circ" to "°",
        "\\\\leftrightarrow" to "↔",
        "\\\\Leftrightarrow" to "⇔",
        "\\\\rightarrow" to "→",
        "\\\\to\\b" to "→",
        "\\\\leftarrow" to "←",
        "\\\\Rightarrow" to "⇒",
        "\\\\therefore" to "∴",
        "\\\\because" to "∵",
        "\\\\subseteq" to "⊆",
        "\\\\subset" to "⊂",
        "\\\\cup" to "∪",
        "\\\\cap" to "∩",
        "\\\\in\\b" to "∈",
        "\\\\notin" to "∉",
        "\\\\forall" to "∀",
        "\\\\exists" to "∃",
        "\\\\sum" to "∑",
        "\\\\prod" to "∏",
        "\\\\int" to "∫",
        "\\\\partial" to "∂",
        "\\\\nabla" to "∇",
        "\\\\Delta\\s+(?=[A-Za-z])" to "Δ",
        "\\\\Delta" to "Δ",
        "\\\\delta" to "δ",
        "\\\\alpha" to "α",
        "\\\\beta" to "β",
        "\\\\gamma" to "γ",
        "\\\\theta" to "θ",
        "\\\\Theta" to "Θ",
        "\\\\lambda" to "λ",
        "\\\\mu" to "μ",
        "\\\\pi" to "π",
        "\\\\rho" to "ρ",
        "\\\\sigma" to "σ",
        "\\\\Sigma" to "Σ",
        "\\\\tau" to "τ",
        "\\\\phi" to "φ",
        "\\\\Phi" to "Φ",
        "\\\\psi" to "ψ",
        "\\\\omega" to "ω",
        "\\\\Omega" to "Ω",
        "\\\\varepsilon" to "ε",
        "\\\\epsilon" to "ε",
        "\\\\eta" to "η",
        "\\\\kappa" to "κ",
        "\\\\nu" to "ν",
        "\\\\quad" to "  ",
        "\\\\qquad" to "   ",
        "\\\\left\\(" to "(",
        "\\\\right\\)" to ")",
        "\\\\left\\[" to "[",
        "\\\\right\\]" to "]",
        "\\\\left\\|" to "|",
        "\\\\right\\|" to "|",
        "\\\\," to " ",
        "\\\\;" to " ",
        "\\\\!" to ""
    ).map { (pattern, replacement) -> Regex(pattern) to replacement }

    fun formatReadableStudyText(raw: String): String {
        if (raw.isEmpty()) return ""
        var text = raw.replace("\r\n", "\n")

        // Remove markdown code fences while keeping content inside
        text = FENCE_START_REGEX.replace(text, "")
        text = FENCE_END_REGEX.replace(text, "")
        text = INLINE_CODE_REGEX.replace(text, "$1")

        // Strip LaTeX math wrappers
        text = LATEX_DISPLAY_MATH_REGEX.replace(text) { it.groupValues[1].trim() }
        text = LATEX_BRACKET_MATH_REGEX.replace(text) { it.groupValues[1].trim() }
        text = LATEX_PAREN_MATH_REGEX.replace(text) { it.groupValues[1].trim() }
        text = INLINE_DOLLAR_MATH_REGEX.replace(text) { it.groupValues[1] }

        // Clean simple powers and subscripts before expanding fractions
        text = text
            .replace("^{2}", "²").replace("^2", "²")
            .replace("^{3}", "³").replace("^3", "³")
            .replace("^{-1}", "⁻¹")
            .replace("^{0}", "⁰")
            .replace("^{1}", "¹")
            .replace("_{0}", "₀").replace("_0", "₀")
            .replace("_{1}", "₁").replace("_1", "₁")
            .replace("_{2}", "₂").replace("_2", "₂")
            .replace("_{3}", "₃").replace("_3", "₃")

        // Unwrap text/mathrm wrappers and convert nested fractions/roots
        repeat(2) {
            text = LATEX_TEXT_WRAP_REGEX.replace(text) { it.groupValues[1] }
            text = LATEX_FRAC_REGEX.replace(text) { match ->
                val num = match.groupValues[1].trim()
                val den = match.groupValues[2].trim()
                val numOut = if (' ' in num || '+' in num || '-' in num) "($num)" else num
                val denOut = if (' ' in den || '+' in den || '-' in den) "($den)" else den
                "$numOut/$denOut"
            }
            text = LATEX_SQRT_REGEX.replace(text) { "√(${it.groupValues[1].trim()})" }
        }

        // Convert common LaTeX symbols to readable Unicode
        for ((regex, replacement) in LATEX_SYMBOLS) {
            text = regex.replace(text, replacement)
        }

        // Remove Markdown headings, bold/italic wrappers, and convert list bullets
        text = HEADING_REGEX.replace(text) { match ->
            match.groupValues[1].trim()
        }
        text = BOLD_ASTERISK_REGEX.replace(text, "$1")
        text = BOLD_UNDER_REGEX.replace(text, "$1")
        text = ITALIC_ASTERISK_REGEX.replace(text, "$1")
        text = BULLET_REGEX.replace(text, "$1• ")

        // Collapse excessive blank lines without aggressively altering streaming tails
        text = MULTI_BLANK_LINES.replace(text, "\n\n")
        return text.trimStart('\n').trimEnd()
    }
}

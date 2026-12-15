package com.example.data.model

data class CatalogChapter(
    val id: String,
    val subject: String,
    val name: String,
    val defaultDifficulty: ChapterDifficulty,
    val topics: List<String>
)

data class CatalogQuestion(
    val id: String,
    val academicYear: String,
    val subject: String,
    val chapterId: String,
    val chapterName: String,
    val topic: String,
    val questionType: QuestionType,
    val sourceCategory: QuestionSourceCategory,
    val marks: Int,
    val difficulty: ChapterDifficulty,
    val sourceLabel: String,
    val prompt: String,
    val options: List<String>,
    val correctAnswer: String,
    val explanation: String,
    val rubricSteps: List<String> = emptyList()
)

data class CatalogFormula(
    val id: String,
    val subject: String,
    val chapterName: String,
    val topic: String,
    val title: String,
    val expression: String,
    val referenceNote: String
)

data class DefaultHabitTemplate(
    val id: String,
    val name: String,
    val targetValue: Long,
    val unit: String
)

object AcademicCatalog {

    val streams: Map<String, List<String>> = mapOf(
        "Science PCM" to listOf("Physics", "Chemistry", "Mathematics", "English Core"),
        "Science PCB" to listOf("Physics", "Chemistry", "Biology", "English Core"),
        "Commerce" to listOf("Accountancy", "Business Studies", "Economics", "Mathematics", "English Core"),
        "Arts/Humanities" to listOf("History", "Political Science", "Economics", "English Core")
    )

    val allSubjects: List<String> = listOf(
        "Physics", "Chemistry", "Mathematics", "English Core",
        "Biology", "Accountancy", "Business Studies", "Economics",
        "History", "Political Science", "Computer Science"
    )

    val chapters: List<CatalogChapter> = listOf(
        // Physics (CBSE Class 12)
        CatalogChapter("phy_01", "Physics", "Electric Charges and Fields", ChapterDifficulty.MEDIUM, listOf("Coulomb's Law", "Electric Field", "Gauss's Law")),
        CatalogChapter("phy_02", "Physics", "Electrostatic Potential and Capacitance", ChapterDifficulty.HARD, listOf("Potential", "Equipotential Surfaces", "Capacitors")),
        CatalogChapter("phy_03", "Physics", "Current Electricity", ChapterDifficulty.MEDIUM, listOf("Drift Velocity", "Ohm's Law", "Kirchhoff's Rules", "Wheatstone Bridge")),
        CatalogChapter("phy_04", "Physics", "Moving Charges and Magnetism", ChapterDifficulty.HARD, listOf("Biot-Savart Law", "Ampere's Circuital Law", "Lorentz Force", "Galvanometer")),
        CatalogChapter("phy_05", "Physics", "Magnetism and Matter", ChapterDifficulty.EASY, listOf("Bar Magnet", "Magnetic Properties")),
        CatalogChapter("phy_06", "Physics", "Electromagnetic Induction", ChapterDifficulty.MEDIUM, listOf("Faraday's Laws", "Lenz's Law", "Self & Mutual Inductance")),
        CatalogChapter("phy_07", "Physics", "Alternating Current", ChapterDifficulty.HARD, listOf("RMS Value", "LCR Series Circuit", "Resonance", "Transformers")),
        CatalogChapter("phy_08", "Physics", "Electromagnetic Waves", ChapterDifficulty.EASY, listOf("Displacement Current", "EM Spectrum")),
        CatalogChapter("phy_09", "Physics", "Ray Optics and Optical Instruments", ChapterDifficulty.HARD, listOf("Refraction", "Lens Maker's Formula", "Prism", "Microscope & Telescope")),
        CatalogChapter("phy_10", "Physics", "Wave Optics", ChapterDifficulty.MEDIUM, listOf("Huygens Principle", "Young's Double Slit", "Diffraction")),
        CatalogChapter("phy_11", "Physics", "Dual Nature of Radiation and Matter", ChapterDifficulty.EASY, listOf("Photoelectric Effect", "de Broglie Wavelength")),
        CatalogChapter("phy_12", "Physics", "Atoms and Nuclei", ChapterDifficulty.MEDIUM, listOf("Bohr Model", "Binding Energy", "Nuclear Reactions")),
        CatalogChapter("phy_13", "Physics", "Semiconductor Electronics", ChapterDifficulty.EASY, listOf("p-n Junction", "Rectifiers")),

        // Chemistry (CBSE Class 12)
        CatalogChapter("chem_01", "Chemistry", "Solutions", ChapterDifficulty.MEDIUM, listOf("Raoult's Law", "Colligative Properties", "van't Hoff Factor")),
        CatalogChapter("chem_02", "Chemistry", "Electrochemistry", ChapterDifficulty.HARD, listOf("Nernst Equation", "Conductance", "Kohlrausch's Law", "Batteries")),
        CatalogChapter("chem_03", "Chemistry", "Chemical Kinetics", ChapterDifficulty.MEDIUM, listOf("Order of Reaction", "Integrated Rate Laws", "Arrhenius Equation")),
        CatalogChapter("chem_04", "Chemistry", "d and f Block Elements", ChapterDifficulty.MEDIUM, listOf("Transition Metals", "Lanthanoid Contraction", "KMnO4 & K2Cr2O7")),
        CatalogChapter("chem_05", "Chemistry", "Coordination Compounds", ChapterDifficulty.HARD, listOf("Werner's Theory", "IUPAC Naming", "Crystal Field Theory")),
        CatalogChapter("chem_06", "Chemistry", "Haloalkanes and Haloarenes", ChapterDifficulty.MEDIUM, listOf("SN1 & SN2", "Optical Activity", "Electrophilic Substitution")),
        CatalogChapter("chem_07", "Chemistry", "Alcohols, Phenols and Ethers", ChapterDifficulty.MEDIUM, listOf("Acidity of Phenols", "Williamson Synthesis", "Lucas Test")),
        CatalogChapter("chem_08", "Chemistry", "Aldehydes, Ketones and Carboxylic Acids", ChapterDifficulty.HARD, listOf("Aldol Condensation", "Cannizzaro Reaction", "Nucleophilic Addition")),
        CatalogChapter("chem_09", "Chemistry", "Amines", ChapterDifficulty.MEDIUM, listOf("Basicity of Amines", "Gabriel Phthalimide", "Diazonium Salts")),
        CatalogChapter("chem_10", "Chemistry", "Biomolecules", ChapterDifficulty.EASY, listOf("Carbohydrates", "Proteins", "Nucleic Acids")),

        // Mathematics (CBSE Class 12)
        CatalogChapter("math_01", "Mathematics", "Relations and Functions", ChapterDifficulty.MEDIUM, listOf("Equivalence Relations", "One-One & Onto Functions")),
        CatalogChapter("math_02", "Mathematics", "Inverse Trigonometric Functions", ChapterDifficulty.EASY, listOf("Principal Value Branch", "Properties")),
        CatalogChapter("math_03", "Mathematics", "Matrices", ChapterDifficulty.EASY, listOf("Matrix Operations", "Symmetric & Skew-Symmetric", "Invertible Matrices")),
        CatalogChapter("math_04", "Mathematics", "Determinants", ChapterDifficulty.MEDIUM, listOf("Minors & Cofactors", "Adjoint & Inverse", "Linear Equations")),
        CatalogChapter("math_05", "Mathematics", "Continuity and Differentiability", ChapterDifficulty.MEDIUM, listOf("Chain Rule", "Implicit Differentiation", "Logarithmic Differentiation")),
        CatalogChapter("math_06", "Mathematics", "Applications of Derivatives", ChapterDifficulty.HARD, listOf("Rate of Change", "Increasing/Decreasing", "Maxima & Minima")),
        CatalogChapter("math_07", "Mathematics", "Integrals", ChapterDifficulty.HARD, listOf("Substitution", "Partial Fractions", "Integration by Parts", "Definite Integrals")),
        CatalogChapter("math_08", "Mathematics", "Applications of Integrals", ChapterDifficulty.MEDIUM, listOf("Area Under Curves")),
        CatalogChapter("math_09", "Mathematics", "Differential Equations", ChapterDifficulty.HARD, listOf("Variable Separable", "Homogeneous", "Linear Differential Equations")),
        CatalogChapter("math_10", "Mathematics", "Vector Algebra", ChapterDifficulty.EASY, listOf("Dot Product", "Cross Product")),
        CatalogChapter("math_11", "Mathematics", "Three Dimensional Geometry", ChapterDifficulty.HARD, listOf("Direction Cosines", "Shortest Distance Between Skew Lines")),
        CatalogChapter("math_12", "Mathematics", "Linear Programming", ChapterDifficulty.EASY, listOf("Feasible Region", "Corner Point Method")),
        CatalogChapter("math_13", "Mathematics", "Probability", ChapterDifficulty.HARD, listOf("Conditional Probability", "Bayes' Theorem", "Random Variables")),

        // English Core
        CatalogChapter("eng_01", "English Core", "Flamingo: Prose & Poetry", ChapterDifficulty.EASY, listOf("Themes", "Literary Devices", "Extract Questions")),
        CatalogChapter("eng_02", "English Core", "Vistas: Supplementary Reader", ChapterDifficulty.EASY, listOf("Character Sketches", "Long Answer Responses")),
        CatalogChapter("eng_03", "English Core", "Writing Skills & Unseen Comprehension", ChapterDifficulty.MEDIUM, listOf("Notices", "Formal Letters", "Article & Report Writing")),

        // Additional Stream Subjects
        CatalogChapter("bio_01", "Biology", "Sexual Reproduction in Flowering Plants", ChapterDifficulty.MEDIUM, listOf("Pollination", "Double Fertilisation")),
        CatalogChapter("bio_02", "Biology", "Molecular Basis of Inheritance", ChapterDifficulty.HARD, listOf("DNA Replication", "Transcription & Translation", "Lac Operon")),
        CatalogChapter("bio_03", "Biology", "Biotechnology: Principles and Processes", ChapterDifficulty.MEDIUM, listOf("PCR", "Recombinant DNA")),
        CatalogChapter("acc_01", "Accountancy", "Accounting for Partnership Firms", ChapterDifficulty.MEDIUM, listOf("Goodwill", "Admission & Retirement")),
        CatalogChapter("acc_02", "Accountancy", "Company Accounts & Cash Flow Statement", ChapterDifficulty.HARD, listOf("Issue of Shares", "Operating Activities")),
        CatalogChapter("bst_01", "Business Studies", "Principles of Management & Planning", ChapterDifficulty.EASY, listOf("Fayol's 14 Principles", "Planning Process")),
        CatalogChapter("eco_01", "Economics", "National Income and Related Aggregates", ChapterDifficulty.MEDIUM, listOf("GDP", "Circular Flow of Income")),
        CatalogChapter("eco_02", "Economics", "Money, Banking & Government Budget", ChapterDifficulty.MEDIUM, listOf("Credit Creation", "Fiscal Deficit"))
    )

    // Questions are generated dynamically from the student's uploaded files, PDFs, or images (no predefined questions)
    val questions: List<CatalogQuestion> = emptyList()

    val formulas: List<CatalogFormula> = listOf(
        // Physics
        CatalogFormula("f_phy_01", "Physics", "Electric Charges and Fields", "Gauss's Law", "Electric Flux & Gauss's Law", "Φ_E = ∮ E · dA = q_enclosed / ε₀", "ε₀ = 8.854 × 10⁻¹² C² N⁻¹ m⁻²"),
        CatalogFormula("f_phy_02", "Physics", "Electric Charges and Fields", "Electric Dipole", "Axial & Equatorial Field (Short Dipole)", "E_axial = 2kp / r³ ,   E_eq = kp / r³", "Torque τ = p × E = pE sinθ"),
        CatalogFormula("f_phy_03", "Physics", "Electrostatic Potential and Capacitance", "Capacitors", "Parallel Plate Capacitance & Energy", "C = Kε₀A / d ,   U = ½CV² = Q² / (2C)", "In series: 1/C_eq = Σ(1/Cᵢ); in parallel: C_eq = ΣCᵢ"),
        CatalogFormula("f_phy_04", "Physics", "Current Electricity", "Drift Velocity", "Current & Mobility", "I = n e A v_d ,   v_d = (eE / m)τ ,   μ = v_d / E", "Resistivity ρ = m / (n e² τ)"),
        CatalogFormula("f_phy_05", "Physics", "Moving Charges and Magnetism", "Biot-Savart Law", "Magnetic Field at Center of Circular Loop", "B = μ₀ N I / (2R)", "Force on moving charge: F = q(v × B)"),
        CatalogFormula("f_phy_06", "Physics", "Electromagnetic Induction", "Faraday & Inductance", "Induced EMF & Self Inductance", "ε = -dΦ_B / dt = -L (dI / dt)", "Magnetic energy stored: U = ½ L I²"),
        CatalogFormula("f_phy_07", "Physics", "Alternating Current", "LCR Circuit", "Impedance & Resonant Frequency", "Z = √[R² + (X_L - X_C)²] ,   f₀ = 1 / (2π√(LC))", "Power P = V_rms I_rms cosφ, where cosφ = R/Z"),
        CatalogFormula("f_phy_08", "Physics", "Ray Optics and Optical Instruments", "Lens Maker's Formula", "Thin Lens Refraction Formula", "1/f = (n₂/n₁ - 1)(1/R₁ - 1/R₂)", "Prism: δ_m + A = 2i , n = sin[(A+δ_m)/2] / sin(A/2)"),
        CatalogFormula("f_phy_09", "Physics", "Wave Optics", "Interference", "Fringe Width in YDSE", "β = λ D / d", "Constructive: Δx = nλ; Destructive: Δx = (n + ½)λ"),
        CatalogFormula("f_phy_10", "Physics", "Dual Nature of Radiation and Matter", "Photoelectric Effect", "Einstein's Photoelectric Equation", "K_max = eV₀ = hν - φ₀ = hc/λ - hc/λ₀", "de Broglie wavelength: λ = h / p = h / √(2mK)"),

        // Chemistry
        CatalogFormula("f_chem_01", "Chemistry", "Solutions", "Colligative Properties", "Elevation in BP & Depression in FP", "ΔT_b = i · K_b · m ,   ΔT_f = i · K_f · m", "Osmotic pressure: π = iCRT"),
        CatalogFormula("f_chem_02", "Chemistry", "Electrochemistry", "Nernst Equation", "Cell EMF at 298 K", "E_cell = E°_cell - (0.059 / n) log Q", "ΔG° = -nFE°_cell = -2.303 RT log K_c"),
        CatalogFormula("f_chem_03", "Chemistry", "Electrochemistry", "Conductance", "Molar Conductivity & Kohlrausch's Law", "Λ_m = (κ × 1000) / M ,   Λ°_m = ν₊λ°₊ + ν₋λ°₋", "Degree of dissociation α = Λ_m / Λ°_m"),
        CatalogFormula("f_chem_04", "Chemistry", "Chemical Kinetics", "First-Order Kinetics", "Rate Constant & Half-Life", "k = (2.303 / t) log([R]₀ / [R]) ,   t₁/₂ = 0.693 / k", "Arrhenius: k = A · e^(-Ea / RT)"),
        CatalogFormula("f_chem_05", "Chemistry", "Aldehydes, Ketones and Carboxylic Acids", "Named Reactions", "Aldol & Cannizzaro Reactions", "2 CH₃CHO —(dil. NaOH)→ CH₃CH(OH)CH₂CHO", "2 HCHO —(conc. NaOH)→ CH₃OH + HCOONa"),

        // Mathematics
        CatalogFormula("f_math_01", "Mathematics", "Inverse Trigonometric Functions", "Identities", "Standard Inverse Trig Relations", "sin⁻¹x + cos⁻¹x = π/2 ,   tan⁻¹x + tan⁻¹y = tan⁻¹[(x+y)/(1-xy)]", "Valid for xy < 1"),
        CatalogFormula("f_math_02", "Mathematics", "Determinants", "Matrix Inverse", "Inverse & Adjoint Identities", "A⁻¹ = (1/|A|) adj(A) ,   |adj A| = |A|^(n-1)", "A(adj A) = (adj A)A = |A| I"),
        CatalogFormula("f_math_03", "Mathematics", "Integrals", "Standard Integrals", "Key Rational & Trigonometric Forms", "∫ dx/(x²+a²) = (1/a)tan⁻¹(x/a) + C", "∫ e^x [f(x) + f'(x)] dx = e^x f(x) + C"),
        CatalogFormula("f_math_04", "Mathematics", "Integrals", "Definite Integral Properties", "King's Property", "∫₀ᵃ f(x) dx = ∫₀ᵃ f(a - x) dx", "∫₋ₐᵃ f(x) dx = 2∫₀ᵃ f(x) dx if f is even, 0 if odd"),
        CatalogFormula("f_math_05", "Mathematics", "Differential Equations", "Linear ODE", "Integrating Factor Method", "dy/dx + Py = Q  ⇒  I.F. = e^(∫P dx)", "Solution: y · (I.F.) = ∫ (Q · I.F.) dx + C"),
        CatalogFormula("f_math_06", "Mathematics", "Three Dimensional Geometry", "Lines in 3D", "Shortest Distance Between Skew Lines", "d = | (a₂ - a₁) · (b₁ × b₂) | / |b₁ × b₂|", "Lines r = a₁ + λb₁ and r = a₂ + μb₂"),
        CatalogFormula("f_math_07", "Mathematics", "Probability", "Bayes' Theorem", "Posterior Probability Formula", "P(Eᵢ|A) = [P(Eᵢ)P(A|Eᵢ)] / Σ [P(Eⱼ)P(A|Eⱼ)]", "Conditional: P(A|B) = P(A ∩ B) / P(B)")
    )

    val defaultHabits: List<DefaultHabitTemplate> = listOf(
        DefaultHabitTemplate("habit_study_hours", "Study Hours", 4L, "hrs"),
        DefaultHabitTemplate("habit_sleep_hours", "Sleep Hours", 7L, "hrs"),
        DefaultHabitTemplate("habit_water_intake", "Water Intake", 8L, "glasses"),
        DefaultHabitTemplate("habit_exercise", "Exercise", 30L, "mins"),
        DefaultHabitTemplate("habit_revision", "Daily Revision", 1L, "session"),
        DefaultHabitTemplate("habit_reading", "NCERT Reading", 20L, "pages")
    )
}

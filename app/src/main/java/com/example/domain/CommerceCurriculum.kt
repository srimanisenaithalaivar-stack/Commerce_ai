package com.example.domain

enum class EducationBoard(val code: String, val label: String, val shortLabel: String) {
    HSC("HSC", "Maharashtra State Board (HSC)", "MH HSC"),
    CBSE("CBSE", "CBSE Board", "CBSE"),
    ICSE("ICSE", "ICSE Board", "ICSE"),
    ISC("ISC", "ISC Board", "ISC"),
    OTHER("OTHER", "Other State Board", "Other");

    companion object {
        fun fromCode(code: String): EducationBoard =
            entries.firstOrNull { it.code == code } ?: HSC
    }
}

enum class CommerceClass(val code: String, val label: String, val shortLabel: String) {
    CLASS_11("CLASS_11", "Class 11 Commerce", "Class 11"),
    CLASS_12("CLASS_12", "Class 12 Commerce", "Class 12");

    companion object {
        fun fromCode(code: String): CommerceClass =
            entries.firstOrNull { it.code == code } ?: CLASS_12
    }
}

enum class StudyLanguage(val code: String, val label: String, val nativeLabel: String) {
    ENGLISH("ENGLISH", "English", "English"),
    HINDI("HINDI", "Hindi", "हिन्दी"),
    MARATHI("MARATHI", "Marathi", "मराठी");

    companion object {
        fun fromCode(code: String): StudyLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class ResponseDepth(val code: String, val label: String, val description: String) {
    EXAM_FOCUSED("EXAM_FOCUSED", "Exam-Focused", "Board marking scheme points & headings"),
    STEP_BY_STEP("STEP_BY_STEP", "Step-by-Step", "Detailed working notes & reasoning"),
    CONCISE("CONCISE", "Quick Revision", "Crisp bullet points & formulas"),
    DEEP_CONCEPT("DEEP_CONCEPT", "Deep Concept", "Beginner-to-advanced conceptual mastery");

    companion object {
        fun fromCode(code: String): ResponseDepth =
            entries.firstOrNull { it.code == code } ?: STEP_BY_STEP
    }
}

enum class NotesLength(val code: String, val label: String) {
    SHORT_REVISION("SHORT_REVISION", "Short Revision"),
    DETAILED("DETAILED", "Detailed Notes"),
    FORMULAS_DEFINITIONS("FORMULAS_DEFINITIONS", "Formulas & Definitions");

    companion object {
        fun fromCode(code: String): NotesLength =
            entries.firstOrNull { it.code == code } ?: DETAILED
    }
}

enum class DifficultyLevel(val code: String, val label: String) {
    BEGINNER("BEGINNER", "Beginner"),
    INTERMEDIATE("INTERMEDIATE", "Intermediate"),
    EXAM_READY("EXAM_READY", "Board Exam-Ready");

    companion object {
        fun fromCode(code: String): DifficultyLevel =
            entries.firstOrNull { it.code == code } ?: EXAM_READY
    }
}

data class CommerceSubject(
    val id: String,
    val name: String,
    val shortName: String,
    val chaptersClass11: List<String>,
    val chaptersClass12: List<String>
) {
    fun chaptersFor(classLevel: CommerceClass): List<String> =
        if (classLevel == CommerceClass.CLASS_11) chaptersClass11 else chaptersClass12
}

object CommerceCurriculum {
    val subjects: List<CommerceSubject> = listOf(
        CommerceSubject(
            id = "accountancy",
            name = "Accountancy & Bookkeeping",
            shortName = "Accountancy",
            chaptersClass11 = listOf(
                "Introduction to Book-keeping & Accountancy",
                "Double Entry Book-keeping & Accounting Equation",
                "Journal Entries",
                "Ledger Posting & Balancing",
                "Subsidiary Books & Cash Book",
                "Bank Reconciliation Statement",
                "Trial Balance & Rectification of Errors",
                "Depreciation Accounting",
                "Final Accounts of a Proprietary Concern",
                "Single Entry System"
            ),
            chaptersClass12 = listOf(
                "Partnership Final Accounts",
                "Accounts of Not-for-Profit Concerns",
                "Admission of a Partner",
                "Retirement & Death of a Partner",
                "Dissolution of Partnership Firm",
                "Bills of Exchange",
                "Company Accounts – Issue of Shares & Debentures",
                "Analysis of Financial Statements & Accounting Ratios",
                "Cash Flow Statement",
                "Computerized Accounting System"
            )
        ),
        CommerceSubject(
            id = "economics",
            name = "Economics",
            shortName = "Economics",
            chaptersClass11 = listOf(
                "Basic Concepts in Economics",
                "Money & Banking Fundamentals",
                "Partition Values & Measures of Dispersion",
                "Economy of Maharashtra & India",
                "Rural Development & Population in India",
                "Unemployment & Poverty",
                "Economic Policy 1991 & Liberalisation",
                "Economic Planning in India"
            ),
            chaptersClass12 = listOf(
                "Introduction to Micro & Macro Economics",
                "Utility Analysis & Consumer Behaviour",
                "Demand Analysis & Elasticity of Demand",
                "Supply Analysis & Producer Equilibrium",
                "Forms of Market & Price Determination",
                "Index Numbers",
                "National Income",
                "Public Finance in India",
                "Money Market & Capital Market in India",
                "Foreign Trade & Balance of Payments"
            )
        ),
        CommerceSubject(
            id = "ocm",
            name = "Organisation of Commerce & Management",
            shortName = "OCM / Business",
            chaptersClass11 = listOf(
                "Introduction to Commerce and Business",
                "Trade – Internal & International",
                "Small Scale Industry & Business",
                "Forms of Business Organisation (Sole, Partnership, Joint Stock)",
                "Forms of Business Organisation (Co-operative & Public Sector)",
                "Institutes Supporting Business",
                "Business Environment",
                "Introduction to Management"
            ),
            chaptersClass12 = listOf(
                "Principles of Management",
                "Functions of Management (Planning to Controlling)",
                "Entrepreneurship Development",
                "Business Services (Banking, Insurance, Transport, Warehousing)",
                "Emerging Modes of Business (E-Business & Outsourcing)",
                "Social Responsibilities of Business",
                "Consumer Protection",
                "Marketing Mix & Strategies"
            )
        ),
        CommerceSubject(
            id = "maths_stats",
            name = "Mathematics & Statistics",
            shortName = "Maths & Stats",
            chaptersClass11 = listOf(
                "Sets, Relations and Functions",
                "Sequence & Series",
                "Permutations & Combinations",
                "Commercial Mathematics (Percentages, Profit & Loss)",
                "Measures of Dispersion",
                "Skewness & Moments",
                "Correlation",
                "Probability Basics"
            ),
            chaptersClass12 = listOf(
                "Mathematical Logic",
                "Matrices & Determinants",
                "Differentiation & Applications in Commerce",
                "Integration & Definite Integrals",
                "Linear Programming Problems (LPP)",
                "Commission, Brokerage & Discount",
                "Insurance, Annuity & Present Value",
                "Time Series & Index Numbers",
                "Linear Regression",
                "Probability Distribution (Binomial, Poisson, Normal)"
            )
        ),
        CommerceSubject(
            id = "business_comm",
            name = "Business Communication",
            shortName = "Bus. Comm.",
            chaptersClass11 = listOf(
                "Fundamentals of Business Communication",
                "Secretary – Role, Qualities & Types",
                "Joint Stock Company Formation",
                "Memorandum & Articles of Association",
                "Company Meetings & Minutes",
                "Business Correspondence Essentials"
            ),
            chaptersClass12 = listOf(
                "Corporate Finance & Capital Structure",
                "Sources of Corporate Finance (Shares, Debentures, Deposits)",
                "Issue of Shares & Allotment Procedure",
                "Correspondence with Members, Debentureholders & Depositors",
                "Depository System (Demat & NSDL/CDSL)",
                "Dividend & Interest Payment",
                "Financial Markets & Stock Exchange"
            )
        ),
        CommerceSubject(
            id = "it",
            name = "Information Technology",
            shortName = "IT",
            chaptersClass11 = listOf(
                "Basics of Information Technology",
                "Introduction to DBMS & SQL",
                "Impressive Web Designing (HTML5 & CSS)",
                "Cyber Law & Digital Security"
            ),
            chaptersClass12 = listOf(
                "Advanced Web Designing",
                "Digital Marketing & SEO",
                "Computerised Accounting with GST (Tally Concepts)",
                "E-Commerce & E-Governance",
                "Database Concepts & Server-Side Scripting",
                "Enterprise Resource Planning (ERP)"
            )
        ),
        CommerceSubject(
            id = "english",
            name = "English",
            shortName = "English",
            chaptersClass11 = listOf(
                "Prose Comprehension & Summary",
                "Poetry Appreciation",
                "Writing Skills (Email, Blog, Expansion of Idea)",
                "Grammar & Vocabulary",
                "Drama & Literary Analysis"
            ),
            chaptersClass12 = listOf(
                "Prose Analysis & Inference",
                "Poetry Appreciation & Figures of Speech",
                "Writing Skills (Drafting Virtual Message, Statement of Purpose, Group Discussion)",
                "Report Writing, Appeal & Speech",
                "Novel Section & Character Sketch"
            )
        ),
        CommerceSubject(
            id = "hindi",
            name = "Hindi",
            shortName = "Hindi",
            chaptersClass11 = listOf(
                "गद्य एवं पद्य व्याख्या",
                "व्यावहारिक हिंदी (पत्र लेखन एवं अनुवाद)",
                "व्याकरण (मुहावरे, रस, अलंकार)",
                "निबंध एवं सारांश लेखन"
            ),
            chaptersClass12 = listOf(
                "साहित्यिक गद्य एवं पद्य समीक्षा",
                "व्यावसायिक पत्राचार एवं फीचर लेखन",
                "व्याकरण एवं वाक्य शुद्धि",
                "अपठित गद्यांश एवं पारिभाषिक शब्दावली"
            )
        )
    )

    val defaultSelectedSubjectNames: List<String> = listOf(
        "Accountancy & Bookkeeping",
        "Economics",
        "Organisation of Commerce & Management",
        "Mathematics & Statistics"
    )

    val markSchemes = listOf(1, 2, 3, 4, 6, 8)

    val examTypes = listOf(
        "Important Practice Questions",
        "MCQs & Objective Bank",
        "Short-Answer Questions",
        "Long-Answer Questions",
        "Model Question Paper",
        "Answer Key & Marking Scheme"
    )

    fun findSubject(nameOrShort: String): CommerceSubject =
        subjects.firstOrNull {
            it.name.equals(nameOrShort, ignoreCase = true) ||
                it.shortName.equals(nameOrShort, ignoreCase = true) ||
                it.id.equals(nameOrShort, ignoreCase = true)
        } ?: subjects.first()
}

package com.example.data

import com.example.R
import com.example.model.Batch
import com.example.model.ExamGoal
import com.example.model.FacultyMember
import com.example.model.Lecture
import com.example.model.LectureTimestamp
import com.example.model.Quiz
import com.example.model.QuizQuestion

object CurriculumCatalog {

    val batches: List<Batch> = listOf(
        Batch(
            id = "lakshya_jee_2027",
            title = "Lakshya JEE 2027",
            subtitle = "Class 12 + JEE Main & Advanced Complete Target Batch",
            examGoal = ExamGoal.IIT_JEE,
            startDate = "Starts 14 Apr • Live + Recorded",
            priceTag = "₹4,499",
            originalPriceTag = "₹5,999",
            tagLabel = "MOST POPULAR",
            bannerRes = R.drawable.img_batch_jee,
            faculty = listOf(
                FacultyMember("Er. Raghav Sir", "Physics", "11+ yrs • IIT Delhi"),
                FacultyMember("Dr. Meera Ma'am", "Chemistry", "9+ yrs • PhD Organic"),
                FacultyMember("Prof. Siddharth Sir", "Maths", "10+ yrs • IIT Bombay")
            ),
            subjects = listOf("Physics", "Chemistry", "Mathematics"),
            totalLecturesLabel = "240+ Lectures • DPPs & Mock Tests",
            lectures = listOf(
                Lecture(
                    id = "lec_lakshya_phy_01",
                    batchId = "lakshya_jee_2027",
                    title = "Electrostatics L1: Coulomb's Law & Superposition",
                    subject = "Physics",
                    instructor = "Er. Raghav Sir",
                    durationSeconds = 2700,
                    isDemoFree = true,
                    summaryPoints = listOf(
                        "Quantization and conservation of electric charge in isolated systems.",
                        "Vector form of Coulomb's Law and dielectric medium permittivity.",
                        "Principle of superposition for continuous charge distributions (rod, ring, arc)."
                    ),
                    keyFormulas = listOf(
                        "F = (1 / 4πε₀) · (q₁q₂ / r²) r̂",
                        "E_ring = (k Q x) / (R² + x²)^(3/2)",
                        "k = 9 × 10⁹ N·m²/C²"
                    ),
                    timestamps = listOf(
                        LectureTimestamp("00:00 Charge Properties", 0),
                        LectureTimestamp("08:30 Vector Coulomb Law", 510),
                        LectureTimestamp("21:15 Ring Axial Field", 1275),
                        LectureTimestamp("34:40 JEE Adv PYQs", 2080)
                    )
                ),
                Lecture(
                    id = "lec_lakshya_phy_02",
                    batchId = "lakshya_jee_2027",
                    title = "Electrostatics L2: Gauss's Law & Flux Symmetry",
                    subject = "Physics",
                    instructor = "Er. Raghav Sir",
                    durationSeconds = 2520,
                    isDemoFree = false,
                    summaryPoints = listOf(
                        "Electric flux through open and closed surfaces using solid angle.",
                        "Choosing Gaussian surfaces for infinite wire, sheet, and spherical shells.",
                        "Cavity electric field inside uniformly charged spheres."
                    ),
                    keyFormulas = listOf(
                        "Φ = ∮ E · dA = q_in / ε₀",
                        "E_sheet = σ / (2ε₀)",
                        "E_cavity = ρ a / (3ε₀)"
                    ),
                    timestamps = listOf(
                        LectureTimestamp("00:00 Electric Flux", 0),
                        LectureTimestamp("11:20 Spherical Shell", 680),
                        LectureTimestamp("26:00 Cavity Trick", 1560)
                    )
                ),
                Lecture(
                    id = "lec_lakshya_chem_01",
                    batchId = "lakshya_jee_2027",
                    title = "Solutions L1: Raoult's Law & Colligative Properties",
                    subject = "Chemistry",
                    instructor = "Dr. Meera Ma'am",
                    durationSeconds = 2400,
                    isDemoFree = true,
                    summaryPoints = listOf(
                        "Concentration terms: Molarity vs Molality temperature dependence.",
                        "Positive and negative deviations from Raoult's Law & Azeotropes.",
                        "Van't Hoff factor (i) for association and dissociation."
                    ),
                    keyFormulas = listOf(
                        "P_total = P°_A X_A + P°_B X_B",
                        "ΔT_b = i · K_b · m",
                        "π = i · C · R · T"
                    ),
                    timestamps = listOf(
                        LectureTimestamp("00:00 Concentration Review", 0),
                        LectureTimestamp("14:00 Raoult's Law", 840),
                        LectureTimestamp("29:10 Van't Hoff Factor", 1750)
                    )
                ),
                Lecture(
                    id = "lec_lakshya_math_01",
                    batchId = "lakshya_jee_2027",
                    title = "Continuity & Differentiability L1: LHL, RHL & Graphs",
                    subject = "Mathematics",
                    instructor = "Prof. Siddharth Sir",
                    durationSeconds = 2880,
                    isDemoFree = false,
                    summaryPoints = listOf(
                        "Checking continuity at boundary points and greatest integer function jumps.",
                        "Intermediate Value Theorem applications in root counting.",
                        "Non-differentiability at sharp corners, vertical tangents, and cusps."
                    ),
                    keyFormulas = listOf(
                        "lim(x→a⁻) f(x) = lim(x→a⁺) f(x) = f(a)",
                        "f'(a⁺) = lim(h→0) [f(a+h) - f(a)] / h"
                    ),
                    timestamps = listOf(
                        LectureTimestamp("00:00 Continuity Basics", 0),
                        LectureTimestamp("16:40 [x] & {x} Graphs", 1000),
                        LectureTimestamp("33:00 IVT Problems", 1980)
                    )
                )
            )
        ),
        Batch(
            id = "arjuna_jee_2028",
            title = "Arjuna JEE 2.0",
            subtitle = "Class 11 Strong Foundation for IIT JEE & Olympiads",
            examGoal = ExamGoal.IIT_JEE,
            startDate = "Starts 05 May • Evening Live",
            priceTag = "₹4,200",
            originalPriceTag = "₹5,400",
            tagLabel = "CLASS 11",
            bannerRes = R.drawable.img_batch_jee,
            faculty = listOf(
                FacultyMember("Er. Raghav Sir", "Physics", "11+ yrs • Mechanics Expert"),
                FacultyMember("Prof. Siddharth Sir", "Maths", "10+ yrs • Calculus & Algebra")
            ),
            subjects = listOf("Physics", "Chemistry", "Mathematics"),
            totalLecturesLabel = "210+ Lectures • NCERT + Adv DPPs",
            lectures = listOf(
                Lecture(
                    id = "lec_arjuna_phy_01",
                    batchId = "arjuna_jee_2028",
                    title = "Kinematics 2D: Projectile Motion & River-Boat",
                    subject = "Physics",
                    instructor = "Er. Raghav Sir",
                    durationSeconds = 2460,
                    isDemoFree = true,
                    summaryPoints = listOf(
                        "Resolving horizontal and vertical components of parabolic trajectory.",
                        "Condition for maximum range on horizontal and inclined planes.",
                        "Relative velocity in river-swimmer shortest path vs shortest time."
                    ),
                    keyFormulas = listOf(
                        "R = u² sin(2θ) / g",
                        "H = u² sin²(θ) / (2g)",
                        "y = x tanθ - g x² / (2 u² cos²θ)"
                    ),
                    timestamps = listOf(
                        LectureTimestamp("00:00 Equations of Motion", 0),
                        LectureTimestamp("15:00 Inclined Plane", 900),
                        LectureTimestamp("28:30 River-Boat Problems", 1710)
                    )
                ),
                Lecture(
                    id = "lec_arjuna_math_01",
                    batchId = "arjuna_jee_2028",
                    title = "Quadratic Equations: Location of Roots",
                    subject = "Mathematics",
                    instructor = "Prof. Siddharth Sir",
                    durationSeconds = 2340,
                    isDemoFree = false,
                    summaryPoints = listOf(
                        "Nature of roots using Discriminant and Vertex position.",
                        "Six standard cases of Location of Roots using D, -b/2a, and a·f(k).",
                        "Common roots conditions and symmetric expressions α² + β²."
                    ),
                    keyFormulas = listOf(
                        "x = (-b ± √(b² - 4ac)) / 2a",
                        "Vertex = (-b/2a, -D/4a)"
                    ),
                    timestamps = listOf(
                        LectureTimestamp("00:00 Graph of ax²+bx+c", 0),
                        LectureTimestamp("18:00 Location of Roots", 1080)
                    )
                )
            )
        ),
        Batch(
            id = "yakeen_neet_2027",
            title = "Yakeen NEET 2.0",
            subtitle = "Dropper Batch • NCERT Line-by-Line + 10,000 Q Bank",
            examGoal = ExamGoal.NEET,
            startDate = "Starts 21 Apr • Daily 3 Classes",
            priceTag = "₹3,999",
            originalPriceTag = "₹5,500",
            tagLabel = "BESTSELLER",
            bannerRes = R.drawable.img_batch_neet,
            faculty = listOf(
                FacultyMember("Dr. Ananya Ma'am", "Botany", "12+ yrs • NCERT Specialist"),
                FacultyMember("Dr. Kabir Sir", "Zoology", "9+ yrs • MBBS AIIMS"),
                FacultyMember("Er. Raghav Sir", "Physics", "NEET Speed Tricks")
            ),
            subjects = listOf("Botany", "Zoology", "Physics", "Chemistry"),
            totalLecturesLabel = "280+ Lectures • AITS Test Series",
            lectures = listOf(
                Lecture(
                    id = "lec_yakeen_zoo_01",
                    batchId = "yakeen_neet_2027",
                    title = "Human Physiology: Cardiac Cycle & ECG Waves",
                    subject = "Zoology",
                    instructor = "Dr. Kabir Sir",
                    durationSeconds = 2580,
                    isDemoFree = true,
                    summaryPoints = listOf(
                        "Double circulation pathway and SA node pacemaker action potential.",
                        "0.8 second cardiac cycle: atrial systole, ventricular systole, joint diastole.",
                        "Interpreting P-wave, QRS complex, and T-wave in standard ECG."
                    ),
                    keyFormulas = listOf(
                        "Cardiac Output = Stroke Volume × Heart Rate (≈ 5040 mL/min)",
                        "Lub (S1): AV valves close | Dub (S2): Semilunar valves close"
                    ),
                    timestamps = listOf(
                        LectureTimestamp("00:00 Heart Anatomy", 0),
                        LectureTimestamp("14:20 Cardiac Cycle 0.8s", 860),
                        LectureTimestamp("27:45 ECG & Disorders", 1665)
                    )
                ),
                Lecture(
                    id = "lec_yakeen_bot_01",
                    batchId = "yakeen_neet_2027",
                    title = "Molecular Basis of Inheritance: Lac Operon & Transcription",
                    subject = "Botany",
                    instructor = "Dr. Ananya Ma'am",
                    durationSeconds = 2400,
                    isDemoFree = false,
                    summaryPoints = listOf(
                        "Semi-conservative DNA replication (Meselson & Stahl experiment).",
                        "Transcription unit: Promoter, Structural gene, Terminator & Polarity.",
                        "Regulation of Lac Operon in presence and absence of lactose."
                    ),
                    keyFormulas = listOf(
                        "DNA (5'→3') → mRNA → Polypeptide (Central Dogma)",
                        "AUG = Start / Methionine | UAA, UAG, UGA = Stop Codons"
                    ),
                    timestamps = listOf(
                        LectureTimestamp("00:00 Replication Enzymes", 0),
                        LectureTimestamp("19:15 Lac Operon", 1155)
                    )
                )
            )
        ),
        Batch(
            id = "sankalp_upsc_2027",
            title = "Sankalp UPSC GS",
            subtitle = "Prelims + Mains Integrated • Current Affairs & Answer Writing",
            examGoal = ExamGoal.UPSC,
            startDate = "Starts 01 May • Bilingual",
            priceTag = "₹7,999",
            originalPriceTag = "₹12,000",
            tagLabel = "FOUNDATION",
            bannerRes = R.drawable.img_batch_upsc,
            faculty = listOf(
                FacultyMember("Prof. Vikramaditya", "Polity", "14+ yrs • Ex-Interview Panel"),
                FacultyMember("Dr. Nandini Ma'am", "Economy", "10+ yrs • UPSC Mentor")
            ),
            subjects = listOf("Polity", "Economy", "History", "CSAT"),
            totalLecturesLabel = "320+ Lectures • Mains Evaluation",
            lectures = listOf(
                Lecture(
                    id = "lec_sankalp_pol_01",
                    batchId = "sankalp_upsc_2027",
                    title = "Indian Polity: Fundamental Rights & Basic Structure",
                    subject = "Polity",
                    instructor = "Prof. Vikramaditya",
                    durationSeconds = 3000,
                    isDemoFree = true,
                    summaryPoints = listOf(
                        "Article 12-35 overview: Enforceability against State and private actions.",
                        "Evolution from Shankari Prasad to Kesavananda Bharati (1973).",
                        "Five Constitutional Writs under Article 32 and Article 226."
                    ),
                    keyFormulas = listOf(
                        "Art 14: Equality before Law | Art 21: Life & Personal Liberty",
                        "Art 32: Heart & Soul of Constitution (Dr. B.R. Ambedkar)"
                    ),
                    timestamps = listOf(
                        LectureTimestamp("00:00 Preamble & Art 12", 0),
                        LectureTimestamp("20:00 Right to Equality", 1200),
                        LectureTimestamp("38:00 Kesavananda Case", 2280)
                    )
                )
            )
        ),
        Batch(
            id = "udaan_class10_2027",
            title = "Udaan Class 10",
            subtitle = "Complete CBSE & State Boards Mastery + NTSE/Olympiad",
            examGoal = ExamGoal.BOARDS_10,
            startDate = "Starts 10 Apr • Interactive Live",
            priceTag = "₹2,499",
            originalPriceTag = "₹3,500",
            tagLabel = "CLASS 10",
            bannerRes = R.drawable.img_batch_upsc,
            faculty = listOf(
                FacultyMember("Ritik Sir", "Mathematics", "8+ yrs • Board Topper Mentor"),
                FacultyMember("Sanya Ma'am", "Science", "7+ yrs • Activity-Based")
            ),
            subjects = listOf("Science", "Mathematics", "Social Studies"),
            totalLecturesLabel = "160+ Lectures • Sample Papers",
            lectures = listOf(
                Lecture(
                    id = "lec_udaan_sci_01",
                    batchId = "udaan_class10_2027",
                    title = "Light: Reflection & Refraction Ray Diagrams",
                    subject = "Science",
                    instructor = "Sanya Ma'am",
                    durationSeconds = 2100,
                    isDemoFree = true,
                    summaryPoints = listOf(
                        "Sign convention for concave and convex spherical mirrors.",
                        "Snell's Law of Refraction and refractive index calculations.",
                        "Lens formula and power of a lens in Dioptres."
                    ),
                    keyFormulas = listOf(
                        "Mirror: 1/f = 1/v + 1/u | Magnification m = -v/u",
                        "Lens: 1/f = 1/v - 1/u | Power P = 1/f(m)"
                    ),
                    timestamps = listOf(
                        LectureTimestamp("00:00 Mirror Ray Diagrams", 0),
                        LectureTimestamp("14:30 Sign Convention", 870),
                        LectureTimestamp("24:00 Lens Numericals", 1440)
                    )
                )
            )
        ),
        Batch(
            id = "parishram_class12_2027",
            title = "Parishram Class 12",
            subtitle = "Class 12 Boards 95%+ Score Booster + CUET",
            examGoal = ExamGoal.BOARDS_12,
            startDate = "Starts 18 Apr • Live + Notes",
            priceTag = "₹2,999",
            originalPriceTag = "₹4,200",
            tagLabel = "BOARDS + CUET",
            bannerRes = R.drawable.img_batch_jee,
            faculty = listOf(
                FacultyMember("Er. Raghav Sir", "Physics", "Board Derivations Expert"),
                FacultyMember("Dr. Meera Ma'am", "Chemistry", "Named Reactions Pro")
            ),
            subjects = listOf("Physics", "Chemistry", "Mathematics"),
            totalLecturesLabel = "190+ Lectures • PYQ Booklets",
            lectures = listOf(
                Lecture(
                    id = "lec_parishram_chem_01",
                    batchId = "parishram_class12_2027",
                    title = "Haloalkanes & Haloarenes: SN1 vs SN2 Mechanisms",
                    subject = "Chemistry",
                    instructor = "Dr. Meera Ma'am",
                    durationSeconds = 2220,
                    isDemoFree = true,
                    summaryPoints = listOf(
                        "Stereochemistry of SN2 (Walden inversion) vs SN1 (racemization).",
                        "Reactivity order of 1°, 2°, 3° alkyl halides in polar protic/aprotic solvents.",
                        "Finkelstein, Swarts, and Wurtz named reactions for Board exams."
                    ),
                    keyFormulas = listOf(
                        "SN2 Rate = k[RX][Nu⁻] (1-step, inversion)",
                        "SN1 Rate = k[RX] (2-step carbocation, racemic)"
                    ),
                    timestamps = listOf(
                        LectureTimestamp("00:00 SN2 Mechanism", 0),
                        LectureTimestamp("17:00 SN1 Carbocation", 1020)
                    )
                )
            )
        )
    )

    val quizzes: List<Quiz> = listOf(
        Quiz(
            id = "univ_all_india_open_mock",
            title = "All-India Universal Open Test",
            subject = "General Aptitude & Science",
            examGoal = ExamGoal.IIT_JEE,
            durationMinutes = 8,
            marksPerCorrect = 4,
            negativeMark = 1,
            difficulty = "Universal Open",
            createdByRole = "Admin & Staff",
            isUniversal = true,
            targetBatchId = "",
            targetBatchTitle = "All Students",
            questions = listOf(
                QuizQuestion(
                    id = "univ_q1",
                    prompt = "If a train covers 120 km at 60 km/h and returns the same distance at 40 km/h, what is its average speed for the whole trip?",
                    options = listOf("50 km/h", "48 km/h", "52 km/h", "45 km/h"),
                    correctIndex = 1,
                    explanation = "Average speed for equal distances = 2v₁v₂ / (v₁ + v₂) = (2 × 60 × 40) / 100 = 48 km/h."
                ),
                QuizQuestion(
                    id = "univ_q2",
                    prompt = "Which gas is primarily responsible for the greenhouse effect on Earth after water vapour?",
                    options = listOf("Nitrogen", "Oxygen", "Carbon Dioxide", "Argon"),
                    correctIndex = 2,
                    explanation = "Carbon dioxide (CO₂) is the main anthropogenic greenhouse gas absorbing outgoing infrared radiation."
                ),
                QuizQuestion(
                    id = "univ_q3",
                    prompt = "The dimensional formula of Power is:",
                    options = listOf("[M¹ L² T⁻³]", "[M¹ L² T⁻²]", "[M¹ L¹ T⁻²]", "[M² L² T⁻³]"),
                    correctIndex = 0,
                    explanation = "Power = Work / Time = [M L² T⁻²] / [T] = [M¹ L² T⁻³]."
                ),
                QuizQuestion(
                    id = "univ_q4",
                    prompt = "Which organelle in eukaryotic cells is known as the 'Powerhouse of the Cell'?",
                    options = listOf("Ribosome", "Golgi Apparatus", "Mitochondria", "Lysosome"),
                    correctIndex = 2,
                    explanation = "Mitochondria synthesize ATP via oxidative phosphorylation, powering cellular processes."
                )
            )
        ),
        Quiz(
            id = "dpp_physics_electrostatics",
            title = "Electrostatics & Gauss Law DPP 01",
            subject = "Physics",
            examGoal = ExamGoal.IIT_JEE,
            durationMinutes = 10,
            marksPerCorrect = 4,
            negativeMark = 1,
            difficulty = "JEE Main",
            isUniversal = false,
            targetBatchId = "lakshya_jee_2027",
            targetBatchTitle = "Lakshya JEE 2027",
            questions = listOf(
                QuizQuestion(
                    id = "q1",
                    prompt = "Two point charges +4q and +q are placed at a distance L apart. Where should a third charge Q be placed on the line joining them so it stays in equilibrium?",
                    options = listOf(
                        "At 2L/3 from +4q",
                        "At L/3 from +4q",
                        "At L/2 from +4q",
                        "At 3L/4 from +4q"
                    ),
                    correctIndex = 0,
                    explanation = "For equilibrium between like charges, Q lies closer to the smaller charge +q: x = L / (1 + √(4q/q)) = L/3 from +q, which is 2L/3 from +4q."
                ),
                QuizQuestion(
                    id = "q2",
                    prompt = "A charge q is placed at the center of one face of a cube of side a. What is the electric flux passing through the cube?",
                    options = listOf("q / ε₀", "q / 2ε₀", "q / 6ε₀", "q / 8ε₀"),
                    correctIndex = 1,
                    explanation = "By placing an identical imaginary cube sharing that face, the charge q is enclosed at the center of a 2-cube system. By symmetry, flux through one cube is q / (2ε₀)."
                ),
                QuizQuestion(
                    id = "q3",
                    prompt = "The electric field inside a uniformly charged hollow spherical shell of radius R and charge Q at distance r < R is:",
                    options = listOf("kQ / r²", "kQ / R²", "Zero", "kQr / R³"),
                    correctIndex = 2,
                    explanation = "By Gauss's Law, a spherical Gaussian surface of radius r < R encloses zero charge (q_in = 0), so the electric field everywhere inside the shell is zero."
                ),
                QuizQuestion(
                    id = "q4",
                    prompt = "If the distance between two point charges is doubled and both charges are doubled, the electrostatic force between them:",
                    options = listOf(
                        "Becomes 4 times",
                        "Remains unchanged",
                        "Becomes half",
                        "Becomes double"
                    ),
                    correctIndex = 1,
                    explanation = "F' = k(2q₁)(2q₂)/(2r)² = 4kq₁q₂ / 4r² = F. Thus the force remains unchanged."
                ),
                QuizQuestion(
                    id = "q5",
                    prompt = "SI unit of electric flux is:",
                    options = listOf("N·m²/C", "N·C/m²", "J/C", "V/m"),
                    correctIndex = 0,
                    explanation = "Electric flux Φ = E · A, where E is in N/C and A is in m², giving N·m²/C (also equivalent to V·m)."
                )
            )
        ),
        Quiz(
            id = "dpp_neet_physiology",
            title = "Human Physiology & Circulation Mock",
            subject = "Biology",
            examGoal = ExamGoal.NEET,
            durationMinutes = 8,
            marksPerCorrect = 4,
            negativeMark = 1,
            difficulty = "NEET NCERT",
            isUniversal = false,
            targetBatchId = "yakeen_neet_2027",
            targetBatchTitle = "Yakeen NEET 2.0",
            questions = listOf(
                QuizQuestion(
                    id = "nq1",
                    prompt = "Which wave of a standard ECG represents the depolarization of the ventricles?",
                    options = listOf("P-wave", "QRS complex", "T-wave", "P-R interval"),
                    correctIndex = 1,
                    explanation = "In an ECG, the P-wave represents atrial depolarization, the QRS complex represents ventricular depolarization, and the T-wave represents ventricular repolarization."
                ),
                QuizQuestion(
                    id = "nq2",
                    prompt = "The second heart sound 'Dub' is associated with the closure of:",
                    options = listOf(
                        "Tricuspid and Bicuspid valves",
                        "Semilunar valves",
                        "Eustachian valve",
                        "Thebesian valve"
                    ),
                    correctIndex = 1,
                    explanation = "S1 ('Lub') is caused by closure of AV (tricuspid & bicuspid) valves; S2 ('Dub') occurs due to closure of semilunar valves at the start of ventricular diastole."
                ),
                QuizQuestion(
                    id = "nq3",
                    prompt = "If Stroke Volume is 70 mL and Heart Rate is 72 beats/min, the Cardiac Output is:",
                    options = listOf("3.50 L/min", "5.04 L/min", "7.20 L/min", "4.20 L/min"),
                    correctIndex = 1,
                    explanation = "Cardiac Output = Stroke Volume × Heart Rate = 70 mL × 72 = 5040 mL/min ≈ 5.04 L/min."
                ),
                QuizQuestion(
                    id = "nq4",
                    prompt = "Which blood group is known as the 'Universal Donor' for red blood cells?",
                    options = listOf("AB+", "AB-", "O-", "O+"),
                    correctIndex = 2,
                    explanation = "O-negative RBCs lack A, B, and Rh antigens on their surface, minimizing agglutination risk in recipients."
                ),
                QuizQuestion(
                    id = "nq5",
                    prompt = "Normal pacemaker of the human heart is located in the:",
                    options = listOf(
                        "Right upper corner of the right atrium",
                        "Lower left corner of the right atrium",
                        "Interventricular septum",
                        "Left atrium wall"
                    ),
                    correctIndex = 0,
                    explanation = "The Sino-Atrial Node (SAN) lies in the right upper corner of the right atrium and initiates 70-75 action potentials per minute."
                )
            )
        ),
        Quiz(
            id = "dpp_upsc_polity",
            title = "Indian Polity & Constitution Sprint",
            subject = "Polity",
            examGoal = ExamGoal.UPSC,
            durationMinutes = 8,
            marksPerCorrect = 2,
            negativeMark = 0,
            difficulty = "UPSC Prelims",
            isUniversal = false,
            targetBatchId = "sankalp_upsc_2027",
            targetBatchTitle = "Sankalp UPSC GS",
            questions = listOf(
                QuizQuestion(
                    id = "uq1",
                    prompt = "Which Supreme Court judgment propounded the 'Basic Structure Doctrine' of the Indian Constitution?",
                    options = listOf(
                        "Golaknath Case (1967)",
                        "Kesavananda Bharati Case (1973)",
                        "Minerva Mills Case (1980)",
                        "A.K. Gopalan Case (1950)"
                    ),
                    correctIndex = 1,
                    explanation = "In Kesavananda Bharati v. State of Kerala (1973), a 13-judge bench ruled that Parliament can amend any part of the Constitution except its Basic Structure."
                ),
                QuizQuestion(
                    id = "uq2",
                    prompt = "Which writ is issued by a court to enquire into the legality of a claim of a person to a public office?",
                    options = listOf("Mandamus", "Certiorari", "Quo-Warranto", "Prohibition"),
                    correctIndex = 2,
                    explanation = "Quo-Warranto literally means 'by what authority or warrant' and prevents illegal usurpation of a public office."
                ),
                QuizQuestion(
                    id = "uq3",
                    prompt = "Article 32 of the Indian Constitution was called the 'Heart and Soul of the Constitution' by:",
                    options = listOf(
                        "Jawaharlal Nehru",
                        "Dr. Rajendra Prasad",
                        "Dr. B.R. Ambedkar",
                        "Sardar Vallabhbhai Patel"
                    ),
                    correctIndex = 2,
                    explanation = "Dr. B.R. Ambedkar described Article 32 (Right to Constitutional Remedies) as the very heart and soul of the Constitution."
                ),
                QuizQuestion(
                    id = "uq4",
                    prompt = "Which Constitutional Amendment lowered the voting age from 21 years to 18 years in India?",
                    options = listOf("42nd Amendment", "44th Amendment", "61st Amendment", "73rd Amendment"),
                    correctIndex = 2,
                    explanation = "The 61st Constitutional Amendment Act of 1988 (effective 1989) amended Article 326 to lower the voting age from 21 to 18."
                )
            )
        ),
        Quiz(
            id = "dpp_boards_optics",
            title = "Class 10 & 12 Optics Quick Test",
            subject = "Science",
            examGoal = ExamGoal.BOARDS_10,
            durationMinutes = 6,
            marksPerCorrect = 4,
            negativeMark = 1,
            difficulty = "Board Pattern",
            isUniversal = false,
            targetBatchId = "udaan_class10_2027",
            targetBatchTitle = "Udaan Class 10",
            questions = listOf(
                QuizQuestion(
                    id = "bq1",
                    prompt = "A convex lens has a focal length of +50 cm. What is its power in Dioptres?",
                    options = listOf("+0.5 D", "+2.0 D", "-2.0 D", "+5.0 D"),
                    correctIndex = 1,
                    explanation = "Power P = 1 / f(in meters) = 1 / 0.50 m = +2.0 D."
                ),
                QuizQuestion(
                    id = "bq2",
                    prompt = "Which mirror is commonly used as a rear-view mirror in vehicles?",
                    options = listOf("Concave mirror", "Plane mirror", "Convex mirror", "Parabolic mirror"),
                    correctIndex = 2,
                    explanation = "A convex mirror always forms an erect, diminished image and provides a much wider field of view."
                ),
                QuizQuestion(
                    id = "bq3",
                    prompt = "When light travels from air into glass (n = 1.5), its speed:",
                    options = listOf(
                        "Increases by 1.5 times",
                        "Decreases by a factor of 1.5",
                        "Remains constant",
                        "Becomes zero"
                    ),
                    correctIndex = 1,
                    explanation = "Speed of light in medium v = c / n = c / 1.5, so it decreases by a factor of 1.5."
                ),
                QuizQuestion(
                    id = "bq4",
                    prompt = "For a real inverted image of the same size as the object formed by a concave mirror, the object is placed at:",
                    options = listOf("Focus F", "Between F and P", "Center of Curvature C", "Infinity"),
                    correctIndex = 2,
                    explanation = "Placing an object at Center of Curvature (C = 2F) yields a real, inverted image of equal size at C."
                )
            )
        )
    )

    fun findBatch(batchId: String): Batch? = batches.firstOrNull { it.id == batchId }

    fun findLecture(lectureId: String): Lecture? =
        batches.flatMap { it.lectures }.firstOrNull { it.id == lectureId }

    fun findQuiz(quizId: String): Quiz? = quizzes.firstOrNull { it.id == quizId }
}

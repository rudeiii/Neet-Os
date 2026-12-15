package com.example.model

/**
 * Authentic NTA / NMC NEET UG syllabus baseline covering Class 11 & 12
 * Physics, Chemistry, and Biology (Botany & Zoology) chapters with core NCERT topics.
 * Used for 1-tap Admin official syllabus seeding and Student quick-start personal syllabus.
 */
object NeetStandardSyllabusPreset {

    const val DEFAULT_TITLE = "NEET UG Official NMC/NTA Syllabus"
    const val DEFAULT_ACADEMIC_YEAR = "2026-27"
    const val DEFAULT_VERSION = "v1.0-NTA"

    fun buildChapters(): List<SyllabusChapter> = physicsChapters + chemistryChapters + biologyChapters

    private val physicsChapters = listOf(
        SyllabusChapter(
            id = "phy_1",
            subject = "Physics",
            chapterName = "Physics and Measurement",
            topics = listOf("Units & Dimensions", "Significant Figures", "Errors in Measurement", "Vernier Callipers & Screw Gauge"),
            priority = "MEDIUM",
            difficulty = "EASY",
            estimatedHours = 4,
            recommendedRevisions = 2
        ),
        SyllabusChapter(
            id = "phy_2",
            subject = "Physics",
            chapterName = "Kinematics",
            topics = listOf("Motion in 1D", "Motion in a Plane", "Projectile Motion", "Relative Velocity", "Uniform Circular Motion"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 7,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "phy_3",
            subject = "Physics",
            chapterName = "Laws of Motion",
            topics = listOf("Newton's Laws", "Friction", "Circular Dynamics", "Banking of Roads", "Free Body Diagrams"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 7,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "phy_4",
            subject = "Physics",
            chapterName = "Work, Energy and Power",
            topics = listOf("Work-Energy Theorem", "Conservative Forces", "Vertical Circular Motion", "Elastic & Inelastic Collisions"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "phy_5",
            subject = "Physics",
            chapterName = "Rotational Motion",
            topics = listOf("Centre of Mass", "Moment of Inertia", "Torque & Angular Momentum", "Rolling Motion"),
            priority = "HIGH",
            difficulty = "HARD",
            estimatedHours = 9,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "phy_6",
            subject = "Physics",
            chapterName = "Gravitation",
            topics = listOf("Kepler's Laws", "Acceleration Due to Gravity", "Gravitational Potential", "Escape & Orbital Velocity"),
            priority = "MEDIUM",
            difficulty = "EASY",
            estimatedHours = 5,
            recommendedRevisions = 2
        ),
        SyllabusChapter(
            id = "phy_7",
            subject = "Physics",
            chapterName = "Properties of Solids and Liquids",
            topics = listOf("Elasticity", "Fluid Pressure & Pascal's Law", "Bernoulli's Principle", "Viscosity & Surface Tension", "Thermal Expansion"),
            priority = "MEDIUM",
            difficulty = "MEDIUM",
            estimatedHours = 7,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "phy_8",
            subject = "Physics",
            chapterName = "Thermodynamics",
            topics = listOf("First Law", "Isothermal & Adiabatic Processes", "Second Law", "Heat Transfer & Calorimetry"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 7,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "phy_9",
            subject = "Physics",
            chapterName = "Kinetic Theory of Gases",
            topics = listOf("Ideal Gas Equation", "RMS Speed", "Degrees of Freedom", "Law of Equipartition of Energy"),
            priority = "MEDIUM",
            difficulty = "EASY",
            estimatedHours = 4,
            recommendedRevisions = 2
        ),
        SyllabusChapter(
            id = "phy_10",
            subject = "Physics",
            chapterName = "Oscillations and Waves",
            topics = listOf("Simple Harmonic Motion", "Simple Pendulum", "Travelling & Standing Waves", "Organ Pipes & Beats"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 8,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "phy_11",
            subject = "Physics",
            chapterName = "Electrostatics",
            topics = listOf("Coulomb's Law", "Gauss's Law", "Electric Potential & Dipole", "Capacitors & Dielectrics"),
            priority = "HIGH",
            difficulty = "HARD",
            estimatedHours = 10,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "phy_12",
            subject = "Physics",
            chapterName = "Current Electricity",
            topics = listOf("Ohm's Law & Drift Velocity", "Kirchhoff's Laws", "Wheatstone & Meter Bridge", "Cells & Internal Resistance"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 8,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "phy_13",
            subject = "Physics",
            chapterName = "Magnetic Effects of Current and Magnetism",
            topics = listOf("Biot-Savart Law", "Ampere's Law", "Lorentz Force", "Moving Coil Galvanometer", "Bar Magnet & Magnetic Materials"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 8,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "phy_14",
            subject = "Physics",
            chapterName = "Electromagnetic Induction and Alternating Currents",
            topics = listOf("Faraday's & Lenz's Laws", "Self & Mutual Inductance", "LCR AC Circuits", "Resonance & Transformers"),
            priority = "HIGH",
            difficulty = "HARD",
            estimatedHours = 8,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "phy_15",
            subject = "Physics",
            chapterName = "Electromagnetic Waves",
            topics = listOf("Displacement Current", "EM Spectrum", "Properties of Transverse EM Waves"),
            priority = "LOW",
            difficulty = "EASY",
            estimatedHours = 3,
            recommendedRevisions = 2
        ),
        SyllabusChapter(
            id = "phy_16",
            subject = "Physics",
            chapterName = "Optics",
            topics = listOf("Reflection & Refraction", "Lens Maker Formula", "Prism & Optical Instruments", "YDSE Interference", "Diffraction & Polarisation"),
            priority = "HIGH",
            difficulty = "HARD",
            estimatedHours = 11,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "phy_17",
            subject = "Physics",
            chapterName = "Dual Nature of Matter and Radiation",
            topics = listOf("Photoelectric Effect", "Einstein's Photoelectric Equation", "de Broglie Wavelength"),
            priority = "HIGH",
            difficulty = "EASY",
            estimatedHours = 4,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "phy_18",
            subject = "Physics",
            chapterName = "Atoms and Nuclei",
            topics = listOf("Bohr Model & Hydrogen Spectrum", "Mass Defect & Binding Energy", "Nuclear Fission & Fusion"),
            priority = "HIGH",
            difficulty = "EASY",
            estimatedHours = 5,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "phy_19",
            subject = "Physics",
            chapterName = "Electronic Devices",
            topics = listOf("Semiconductors", "p-n Junction Diode & Rectifiers", "Zener Diode", "Logic Gates (AND, OR, NOT, NAND, NOR)"),
            priority = "HIGH",
            difficulty = "EASY",
            estimatedHours = 6,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "phy_20",
            subject = "Physics",
            chapterName = "Experimental Skills in Physics",
            topics = listOf("Simple Pendulum", "Meter Scale", "Young's Modulus", "Ohm's Law & Focal Length Experiments"),
            priority = "MEDIUM",
            difficulty = "EASY",
            estimatedHours = 4,
            recommendedRevisions = 2
        )
    )

    private val chemistryChapters = listOf(
        SyllabusChapter(
            id = "che_1",
            subject = "Chemistry",
            chapterName = "Some Basic Concepts in Chemistry",
            topics = listOf("Mole Concept", "Stoichiometry", "Limiting Reagent", "Concentration Terms (Molarity, Molality)"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "che_2",
            subject = "Chemistry",
            chapterName = "Atomic Structure",
            topics = listOf("Bohr Model", "Quantum Numbers", "Orbitals & Shapes", "Aufbau, Pauli & Hund's Rules"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "che_3",
            subject = "Chemistry",
            chapterName = "Chemical Bonding and Molecular Structure",
            topics = listOf("VSEPR Theory", "Hybridisation", "Molecular Orbital Theory", "Dipole Moment & Hydrogen Bonding"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 8,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "che_4",
            subject = "Chemistry",
            chapterName = "Chemical Thermodynamics",
            topics = listOf("Enthalpy & Hess's Law", "Entropy", "Gibbs Free Energy", "Spontaneity Criteria"),
            priority = "HIGH",
            difficulty = "HARD",
            estimatedHours = 7,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "che_5",
            subject = "Chemistry",
            chapterName = "Solutions",
            topics = listOf("Raoult's Law", "Ideal & Non-Ideal Solutions", "Colligative Properties", "van't Hoff Factor"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "che_6",
            subject = "Chemistry",
            chapterName = "Equilibrium",
            topics = listOf("Kp & Kc", "Le Chatelier's Principle", "Ionic Equilibrium & pH", "Buffer Solutions & Solubility Product"),
            priority = "HIGH",
            difficulty = "HARD",
            estimatedHours = 9,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "che_7",
            subject = "Chemistry",
            chapterName = "Redox Reactions and Electrochemistry",
            topics = listOf("Oxidation Numbers & Balancing", "Nernst Equation", "Conductance & Kohlrausch's Law", "Faraday's Laws of Electrolysis"),
            priority = "HIGH",
            difficulty = "HARD",
            estimatedHours = 8,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "che_8",
            subject = "Chemistry",
            chapterName = "Chemical Kinetics",
            topics = listOf("Order & Molecularity", "Zero & First Order Integrated Rate Laws", "Half-life", "Arrhenius Equation"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "che_9",
            subject = "Chemistry",
            chapterName = "Classification of Elements and Periodicity",
            topics = listOf("Modern Periodic Table", "Atomic & Ionic Radii", "Ionisation Enthalpy", "Electronegativity & Electron Gain Enthalpy"),
            priority = "HIGH",
            difficulty = "EASY",
            estimatedHours = 4,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "che_10",
            subject = "Chemistry",
            chapterName = "p-Block Elements",
            topics = listOf("Group 13 to 18 Trends", "Anomalous Behaviour", "Allotropes & Oxoacids", "Interhalogen Compounds"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 8,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "che_11",
            subject = "Chemistry",
            chapterName = "d- and f-Block Elements",
            topics = listOf("Transition Metal Properties", "K2Cr2O7 & KMnO4", "Lanthanoid Contraction", "Actinoids"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "che_12",
            subject = "Chemistry",
            chapterName = "Coordination Compounds",
            topics = listOf("Werner's Theory & IUPAC Naming", "Isomerism", "VBT & Crystal Field Theory", "Metal Carbonyls"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 7,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "che_13",
            subject = "Chemistry",
            chapterName = "Purification and Characterisation of Organic Compounds",
            topics = listOf("Distillation & Chromatography", "Lassaigne's Test", "Quantitative Estimation (Kjeldahl, Dumas, Carius)"),
            priority = "MEDIUM",
            difficulty = "EASY",
            estimatedHours = 4,
            recommendedRevisions = 2
        ),
        SyllabusChapter(
            id = "che_14",
            subject = "Chemistry",
            chapterName = "Some Basic Principles of Organic Chemistry (GOC)",
            topics = listOf("IUPAC Nomenclature", "Isomerism", "Inductive, Resonance & Hyperconjugation", "Carbocations, Carbanions & Free Radicals"),
            priority = "HIGH",
            difficulty = "HARD",
            estimatedHours = 9,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "che_15",
            subject = "Chemistry",
            chapterName = "Hydrocarbons",
            topics = listOf("Alkanes & Conformations", "Alkenes (Markovnikov, Ozonolysis)", "Alkynes", "Aromatic Electrophilic Substitution"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 8,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "che_16",
            subject = "Chemistry",
            chapterName = "Organic Compounds Containing Halogens",
            topics = listOf("SN1 & SN2 Mechanisms", "Elimination Reactions (E1/E2)", "Haloarenes", "Stereochemistry & Optical Activity"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "che_17",
            subject = "Chemistry",
            chapterName = "Organic Compounds Containing Oxygen",
            topics = listOf("Alcohols, Phenols & Ethers", "Aldehydes & Ketones (Aldol, Cannizzaro)", "Carboxylic Acids & Derivatives"),
            priority = "HIGH",
            difficulty = "HARD",
            estimatedHours = 10,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "che_18",
            subject = "Chemistry",
            chapterName = "Organic Compounds Containing Nitrogen",
            topics = listOf("Basicity of Amines", "Gabriel Phthalimide & Hoffmann Bromamide", "Hinsberg Test", "Diazonium Salts"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "che_19",
            subject = "Chemistry",
            chapterName = "Biomolecules",
            topics = listOf("Carbohydrates & Glucose Structure", "Amino Acids & Proteins", "Enzymes, Vitamins & Nucleic Acids"),
            priority = "HIGH",
            difficulty = "EASY",
            estimatedHours = 5,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "che_20",
            subject = "Chemistry",
            chapterName = "Principles Related to Practical Chemistry",
            topics = listOf("Salt Analysis (Cations & Anions)", "Functional Group Detection", "Volumetric Titrations"),
            priority = "MEDIUM",
            difficulty = "MEDIUM",
            estimatedHours = 4,
            recommendedRevisions = 2
        )
    )

    private val biologyChapters = listOf(
        SyllabusChapter(
            id = "bio_1",
            subject = "Biology",
            chapterName = "The Living World",
            topics = listOf("Biodiversity", "Binomial Nomenclature", "Taxonomic Hierarchy"),
            priority = "LOW",
            difficulty = "EASY",
            estimatedHours = 3,
            recommendedRevisions = 2
        ),
        SyllabusChapter(
            id = "bio_2",
            subject = "Biology",
            chapterName = "Biological Classification",
            topics = listOf("Five Kingdom Classification", "Monera & Protista", "Fungi Classes", "Viruses, Viroids & Lichens"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 5,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_3",
            subject = "Biology",
            chapterName = "Plant Kingdom",
            topics = listOf("Algae (Chlorophyceae, Phaeophyceae, Rhodophyceae)", "Bryophytes", "Pteridophytes", "Gymnosperms"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 5,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_4",
            subject = "Biology",
            chapterName = "Animal Kingdom",
            topics = listOf("Basis of Classification", "Non-Chordate Phyla", "Chordata & Vertebrata Classes"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 7,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_5",
            subject = "Biology",
            chapterName = "Morphology of Flowering Plants",
            topics = listOf("Root, Stem & Leaf Modifications", "Inflorescence & Flower Parts", "Aestivation & Placentation", "Plant Families"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_6",
            subject = "Biology",
            chapterName = "Anatomy of Flowering Plants",
            topics = listOf("Tissue Systems", "Dicot & Monocot Root, Stem & Leaf Anatomy", "Vascular Bundles"),
            priority = "MEDIUM",
            difficulty = "MEDIUM",
            estimatedHours = 5,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_7",
            subject = "Biology",
            chapterName = "Structural Organisation in Animals",
            topics = listOf("Animal Tissues", "Morphology & Anatomy of Frog"),
            priority = "MEDIUM",
            difficulty = "EASY",
            estimatedHours = 4,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_8",
            subject = "Biology",
            chapterName = "Cell: The Unit of Life",
            topics = listOf("Prokaryotic & Eukaryotic Cells", "Endomembrane System", "Mitochondria & Plastids", "Nucleus & Cytoskeleton"),
            priority = "HIGH",
            difficulty = "EASY",
            estimatedHours = 6,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_9",
            subject = "Biology",
            chapterName = "Biomolecules (Biology)",
            topics = listOf("Primary & Secondary Metabolites", "Proteins, Polysaccharides & Nucleic Acids", "Enzyme Kinetics & Inhibition"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 5,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_10",
            subject = "Biology",
            chapterName = "Cell Cycle and Cell Division",
            topics = listOf("Interphase (G1, S, G2)", "Mitosis Stages", "Meiosis I & II", "Crossing Over & Significance"),
            priority = "HIGH",
            difficulty = "EASY",
            estimatedHours = 5,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_11",
            subject = "Biology",
            chapterName = "Photosynthesis in Higher Plants",
            topics = listOf("Light Reaction & Z-Scheme", "Cyclic & Non-Cyclic Photophosphorylation", "Calvin Cycle (C3)", "C4 Pathway & Photorespiration"),
            priority = "HIGH",
            difficulty = "HARD",
            estimatedHours = 7,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_12",
            subject = "Biology",
            chapterName = "Respiration in Plants",
            topics = listOf("Glycolysis", "Fermentation", "Krebs Cycle", "Electron Transport System & Respiratory Quotient"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_13",
            subject = "Biology",
            chapterName = "Plant Growth and Development",
            topics = listOf("Growth Curves", "Differentiation", "Plant Growth Regulators (Auxin, Gibberellin, Cytokinin, Ethylene, ABA)"),
            priority = "HIGH",
            difficulty = "EASY",
            estimatedHours = 4,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_14",
            subject = "Biology",
            chapterName = "Breathing and Exchange of Gases",
            topics = listOf("Respiratory Volumes & Capacities", "O2 & CO2 Transport", "Oxygen Dissociation Curve", "Respiratory Disorders"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 5,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_15",
            subject = "Biology",
            chapterName = "Body Fluids and Circulation",
            topics = listOf("Blood Groups & Coagulation", "Cardiac Cycle & ECG", "Double Circulation", "Regulation of Cardiac Activity"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_16",
            subject = "Biology",
            chapterName = "Excretory Products and Their Elimination",
            topics = listOf("Nephron Structure", "Urine Formation & Counter-Current Mechanism", "RAAS & ANF Regulation", "Disorders"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 5,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_17",
            subject = "Biology",
            chapterName = "Locomotion and Movement",
            topics = listOf("Skeletal Muscle & Sarcomere", "Sliding Filament Theory", "Human Skeletal System", "Joints & Disorders"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 5,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_18",
            subject = "Biology",
            chapterName = "Neural Control and Coordination",
            topics = listOf("Neuron & Nerve Impulse Conduction", "Synaptic Transmission", "Central Nervous System (Forebrain, Midbrain, Hindbrain)"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_19",
            subject = "Biology",
            chapterName = "Chemical Coordination and Integration",
            topics = listOf("Hypothalamus & Pituitary", "Thyroid, Parathyroid, Adrenal & Pancreas", "Mechanism of Hormone Action"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_20",
            subject = "Biology",
            chapterName = "Sexual Reproduction in Flowering Plants",
            topics = listOf("Microsporogenesis & Megasporogenesis", "Pollination & Outbreeding Devices", "Double Fertilisation", "Apomixis & Polyembryony"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_21",
            subject = "Biology",
            chapterName = "Human Reproduction",
            topics = listOf("Male & Female Reproductive Systems", "Gametogenesis", "Menstrual Cycle", "Fertilisation, Implantation & Parturition"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 7,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_22",
            subject = "Biology",
            chapterName = "Reproductive Health",
            topics = listOf("Contraceptive Methods", "MTP & STIs", "Assisted Reproductive Technologies (IVF, ZIFT, GIFT, ICSI)"),
            priority = "HIGH",
            difficulty = "EASY",
            estimatedHours = 4,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_23",
            subject = "Biology",
            chapterName = "Principles of Inheritance and Variation",
            topics = listOf("Mendelian Laws", "Incomplete Dominance & Codominance", "Linkage & Recombination", "Pedigree Analysis & Genetic Disorders"),
            priority = "HIGH",
            difficulty = "HARD",
            estimatedHours = 9,
            recommendedRevisions = 5
        ),
        SyllabusChapter(
            id = "bio_24",
            subject = "Biology",
            chapterName = "Molecular Basis of Inheritance",
            topics = listOf("DNA Structure & Packaging", "Replication, Transcription & Translation", "Genetic Code", "Lac Operon", "Human Genome Project & DNA Fingerprinting"),
            priority = "HIGH",
            difficulty = "HARD",
            estimatedHours = 10,
            recommendedRevisions = 5
        ),
        SyllabusChapter(
            id = "bio_25",
            subject = "Biology",
            chapterName = "Evolution",
            topics = listOf("Origin of Life", "Evidences of Evolution", "Hardy-Weinberg Principle", "Adaptive Radiation & Human Evolution"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_26",
            subject = "Biology",
            chapterName = "Human Health and Disease",
            topics = listOf("Common Infectious Diseases", "Innate & Acquired Immunity", "Vaccination & Allergies", "AIDS, Cancer & Drug Abuse"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 7,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_27",
            subject = "Biology",
            chapterName = "Microbes in Human Welfare",
            topics = listOf("Household & Industrial Microbes", "Sewage Treatment", "Biogas Production", "Biocontrol Agents & Biofertilisers"),
            priority = "MEDIUM",
            difficulty = "EASY",
            estimatedHours = 4,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_28",
            subject = "Biology",
            chapterName = "Biotechnology: Principles and Processes",
            topics = listOf("Restriction Enzymes & Cloning Vectors (pBR322)", "Gel Electrophoresis", "PCR", "Bioreactors & Downstream Processing"),
            priority = "HIGH",
            difficulty = "MEDIUM",
            estimatedHours = 6,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_29",
            subject = "Biology",
            chapterName = "Biotechnology and Its Applications",
            topics = listOf("Bt Cotton & RNA Interference", "Recombinant Insulin", "Gene Therapy (ADA)", "Molecular Diagnostics & Biopiracy"),
            priority = "HIGH",
            difficulty = "EASY",
            estimatedHours = 5,
            recommendedRevisions = 4
        ),
        SyllabusChapter(
            id = "bio_30",
            subject = "Biology",
            chapterName = "Organisms and Populations",
            topics = listOf("Population Attributes & Growth Models", "Age Pyramids", "Population Interactions (Mutualism, Commensalism, Parasitism, Competition)"),
            priority = "HIGH",
            difficulty = "EASY",
            estimatedHours = 5,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_31",
            subject = "Biology",
            chapterName = "Ecosystem",
            topics = listOf("Productivity & Decomposition", "Energy Flow & Ecological Pyramids", "10% Law"),
            priority = "MEDIUM",
            difficulty = "EASY",
            estimatedHours = 4,
            recommendedRevisions = 3
        ),
        SyllabusChapter(
            id = "bio_32",
            subject = "Biology",
            chapterName = "Biodiversity and Conservation",
            topics = listOf("Latitudinal Gradients & Species-Area Relationship", "Causes of Biodiversity Loss", "In-Situ & Ex-Situ Conservation"),
            priority = "HIGH",
            difficulty = "EASY",
            estimatedHours = 4,
            recommendedRevisions = 3
        )
    )
}

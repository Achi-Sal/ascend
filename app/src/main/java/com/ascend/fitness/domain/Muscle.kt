package com.ascend.fitness.domain

/** Body region used for grouping muscles and deriving hunter stats. */
enum class Region(val label: String) {
    PUSH("Push"),
    PULL("Pull"),
    ARMS("Arms"),
    CORE("Core"),
    LEGS("Legs"),
}

/**
 * The 18 trainable muscle groups tracked by the app. The split follows how
 * the resistance-training literature measures and targets muscles (see
 * docs/RESEARCH.md): deltoid heads are separated because they respond to
 * different movements, and the trapezius is split into its upper fibres
 * (elevation, e.g. shrugs) and mid/lower fibres plus the scapular muscles
 * (retraction, e.g. rows).
 */
enum class Muscle(
    val displayName: String,
    val anatomy: String,
    val region: Region,
) {
    CHEST("Chest", "Pectoralis major (clavicular + sternal heads), pectoralis minor", Region.PUSH),
    FRONT_DELTS("Front Delts", "Anterior deltoid", Region.PUSH),
    SIDE_DELTS("Side Delts", "Lateral (medial) deltoid", Region.PUSH),
    REAR_DELTS("Rear Delts", "Posterior deltoid", Region.PULL),
    TRAPS("Traps", "Upper trapezius, levator scapulae", Region.PULL),
    UPPER_BACK("Upper Back", "Middle & lower trapezius, rhomboids, infraspinatus, teres major/minor", Region.PULL),
    LATS("Lats", "Latissimus dorsi", Region.PULL),
    LOWER_BACK("Lower Back", "Erector spinae, multifidus", Region.CORE),
    BICEPS("Biceps", "Biceps brachii, brachialis (elbow flexors)", Region.ARMS),
    TRICEPS("Triceps", "Triceps brachii (long, lateral, medial heads)", Region.ARMS),
    FOREARMS("Forearms", "Brachioradialis, wrist flexors & extensors", Region.ARMS),
    ABS("Abs", "Rectus abdominis", Region.CORE),
    OBLIQUES("Obliques", "External & internal obliques, serratus anterior", Region.CORE),
    GLUTES("Glutes", "Gluteus maximus, medius & minimus", Region.LEGS),
    QUADS("Quads", "Quadriceps femoris (vasti + rectus femoris)", Region.LEGS),
    HAMSTRINGS("Hamstrings", "Biceps femoris, semitendinosus, semimembranosus", Region.LEGS),
    ADDUCTORS("Adductors", "Adductor magnus, longus, brevis, gracilis", Region.LEGS),
    CALVES("Calves", "Gastrocnemius, soleus", Region.LEGS);

    companion object {
        fun fromName(name: String): Muscle? = entries.firstOrNull { it.name == name }
    }
}

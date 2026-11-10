package com.example.folio.data

/**
 * Proyectos y tareas iniciales, tomados de las hojas "MUCHO POR HACER"
 * (ToDo General + Hoja 4). Solo se insertan en la primera ejecución.
 */
object Seed {
    suspend fun run(db: FolioDatabase) {
        val projects = db.projects()
        val tasks = db.tasks()
        var order = 0

        suspend fun project(
            name: String,
            color: Long,
            parent: Long? = null,
            kind: ProjectKind = ProjectKind.PROJECT,
            description: String = "",
        ): Long = projects.upsert(
            Project(
                name = name,
                parentId = parent,
                color = color,
                kind = kind,
                description = description,
                sortOrder = order++,
            ),
        )

        suspend fun task(title: String, projectId: Long, notes: String = "") {
            tasks.upsert(Task(title = title, projectId = projectId, notes = notes))
        }

        val green = 0xFF2E7D32
        val victikor = project(
            "Victikor", green,
            description = "HDV, certificados, posts de IG, poemas, esculturas de papel, dibujos, " +
                "música, idiomas, diseños, juegos/apps/webs, origami, historia, escribir, mapas",
        )
        val origami = project("Origami", green, victikor, description = "Folded by Me")
        task("Folded by me (IG)", origami)
        task(
            "Curso", origami,
            "https://www.youtube.com/watch?v=VkdacD5b9l0&list=PLqtm_u5WtnE5GWdZxx_agDNHsl2HTvLd3",
        )
        val musica = project("Música", green, victikor)
        task("Plan", musica)
        val idiomas = project(
            "Idiomas", green, victikor,
            description = "Francés, italiano, portugués, chino, árabe, ruso",
        )
        val frances = project("Francés", 0xFF1565C0, idiomas)
        task("Plan", frances)
        project("Italiano", 0xFF2E7D32, idiomas)
        project("Portugués", 0xFFC62828, idiomas)
        val historia = project("Historia y geografía", green, victikor)
        task("Apuntes", historia)
        task("Filosofía política", historia)

        val photos = project("Φhotos", 0xFF37474F)
        task("Plan", photos)

        val varts = project(
            "VARTS", 0xFFC62828,
            description = "Diseño · Posters (música, películas, juegos, libros), Gonza, logos, motion design",
        )
        listOf("Posters", "Canciones", "Películas", "Edificios", "Diseño de marcas")
            .forEach { task(it, varts) }

        val sevenHood = project("Seven Hood", 0xFFA0522D, description = "Diseños en Blender · Web")
        task("Diseños", sevenHood)

        val bacata = project("Bacata Creative", 0xFF455A64)
        val software = project("Bacata Software", 0xFF455A64, bacata)
        project("Routify", 0xFF0277BD, software)
        project("Folio", 0xFF1F7A4D, software)
        val interactive = project("Bacata Interactive", 0xFF455A64, bacata)
        listOf("KoPá", "BGTA", "Project Utopia", "Monopoly", "City Simulator", "MiniCraft")
            .forEach { project(it, 0xFF6A1B9A, interactive) }

        val voces = project(
            "Voces del Todo", 0xFF5C6B7A,
            description = "Vanguardia Pública · Diseño VP, El santo grial, calendario interactivo",
        )
        task("Diseño principal", voces)
        task("Primer guion", voces)

        val paperGarden = project("Paper Garden", 0xFF8D6E63, description = "Web")
        listOf("Tarjeta", "Ramos Frank 3", "Página", "Corregir Instagram")
            .forEach { task(it, paperGarden) }

        val dreamZone = project("Dream Zone", 0xFF1565C0, description = "Web · Logo alternativo")
        task("Tarjeta", dreamZone)
        task("Corrección post", dreamZone)

        val leclair = project(
            "Victor Leclair", 0xFF00695C,
            description = "Santuario/EADC/US/HELT/EMM/CEET, Filosofía de un infeliz, Isla Avión, " +
                "Pájaros Grandes, Wendigo",
        )
        task("Libros", leclair)
        task("Portadas", leclair)

        val rosario = project(
            "Universidad del Rosario", 0xFF9E1B32, kind = ProjectKind.UNIVERSITY,
            description = "Desarrollo de Software / Ingeniero de Datos",
        )
        task("Parcial…", rosario)

        val poli = project(
            "Politécnico Grancolombiano", 0xFF0277BD, kind = ProjectKind.UNIVERSITY,
            description = "Diseñador Gráfico",
        )
        task("Parcial…", poli)
    }
}

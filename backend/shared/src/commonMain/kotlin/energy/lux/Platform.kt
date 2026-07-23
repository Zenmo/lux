package energy.lux

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
package com.example.game

import androidx.compose.runtime.Immutable

enum class GameScreen {
    LOADING,
    MENU,
    CAMPAIGN,
    STORE,
    EQUIPMENT,
    PROFILE,
    PLAYING,
    PAUSED,
    STAGE_CLEAR,
    GAME_OVER
}

sealed interface LoadingState {
    data object CheckingConnection : LoadingState
    data class LoadingAssets(val progress: Float, val statusRes: Int) : LoadingState
    data class ConnectionFailed(val isReconnect: Boolean = false) : LoadingState
    data object Ready : LoadingState
}

enum class Difficulty(
    val label: String,
    val enemyHpScale: Float,
    val enemyDmgScale: Float,
    val spawnRateScale: Float,
    val scoreMultiplier: Float
) {
    RECRUIT("EASY", 0.78f, 0.75f, 0.85f, 0.85f),
    VETERAN("NORMAL", 1.0f, 1.0f, 1.0f, 1.0f),
    ELITE("HARD", 1.32f, 1.28f, 1.22f, 1.4f)
}

enum class MovementControlMode(val label: String) {
    FIXED_JOYSTICK("FIXED"),
    FLOATING_JOYSTICK("FLOATING"),
    NO_JOYSTICK("DRAG")
}

enum class ShootingControlMode(val label: String) {
    AUTO("AUTO"),
    MANUAL("MANUAL")
}

enum class WeaponType(
    val cosmeticAssetId: String,
    val shortName: String,
    val displayName: String,
    val roleLabel: String,
    val caliber: String,
    val specialTitle: String,
    val specialDesc: String,
    val damage: Float,
    val fireInterval: Float,
    val bulletSpeed: Float,
    val spreadRad: Float,
    val pellets: Int,
    val magSize: Int,
    val reloadTime: Float,
    val effectiveRangeMeters: Int,
    val range: Float,
    val recoilShake: Float,
    val unlockCost: Int = 0
) {
    PISTOL(
        cosmeticAssetId = "cosmetic_weapon_pistol",
        shortName = "G17",
        displayName = "Glock 17",
        roleLabel = "SIDEARM",
        caliber = "9×19mm",
        specialTitle = "QUICK-DRAW",
        specialDesc = "Fast 1.4s reload & +8% move speed",
        damage = 24f,
        fireInterval = 0.24f,
        bulletSpeed = 980f,
        spreadRad = 0.055f,
        pellets = 1,
        magSize = 17,
        reloadTime = 1.40f,
        effectiveRangeMeters = 50,
        range = 330f,
        recoilShake = 2.0f,
        unlockCost = 0
    ),
    REVOLVER(
        cosmeticAssetId = "cosmetic_weapon_revolver",
        shortName = "PYTH",
        displayName = "Colt Python .357",
        roleLabel = "MAGNUM",
        caliber = ".357 Mag",
        specialTitle = "ARMOR-PIERCING",
        specialDesc = "Pierces 1 foe • +30% vs heavy armor",
        damage = 52f,
        fireInterval = 0.56f,
        bulletSpeed = 1220f,
        spreadRad = 0.025f,
        pellets = 1,
        magSize = 6,
        reloadTime = 2.70f,
        effectiveRangeMeters = 75,
        range = 375f,
        recoilShake = 5.8f,
        unlockCost = 180
    ),
    MP5(
        cosmeticAssetId = "cosmetic_weapon_mp5",
        shortName = "MP5",
        displayName = "HK MP5",
        roleLabel = "SMG",
        caliber = "9×19mm",
        specialTitle = "BURST STABILIZER",
        specialDesc = "Every 3rd shot is pinpoint (+10% spd)",
        damage = 26f,
        fireInterval = 0.075f,
        bulletSpeed = 1020f,
        spreadRad = 0.064f,
        pellets = 1,
        magSize = 30,
        reloadTime = 1.95f,
        effectiveRangeMeters = 150,
        range = 440f,
        recoilShake = 1.9f,
        unlockCost = 240
    ),
    UZI(
        cosmeticAssetId = "cosmetic_weapon_uzi",
        shortName = "UZI",
        displayName = "Micro Uzi",
        roleLabel = "SMG",
        caliber = "9×19mm",
        specialTitle = "BULLET STORM",
        specialDesc = "Hits ramp fire rate up to +25%",
        damage = 20f,
        fireInterval = 0.055f,
        bulletSpeed = 930f,
        spreadRad = 0.125f,
        pellets = 1,
        magSize = 32,
        reloadTime = 1.70f,
        effectiveRangeMeters = 100,
        range = 400f,
        recoilShake = 1.6f,
        unlockCost = 300
    ),
    REMINGTON_870(
        cosmeticAssetId = "cosmetic_weapon_remington_870",
        shortName = "M870",
        displayName = "Remington 870",
        roleLabel = "SHOTGUN",
        caliber = "12 Gauge",
        specialTitle = "BREACHER KICK",
        specialDesc = "Heavy knockback blasts foes back",
        damage = 18f,
        fireInterval = 0.68f,
        bulletSpeed = 890f,
        spreadRad = 0.27f,
        pellets = 8,
        magSize = 6,
        reloadTime = 2.90f,
        effectiveRangeMeters = 40,
        range = 295f,
        recoilShake = 7.4f,
        unlockCost = 360
    ),
    SPAS_12(
        cosmeticAssetId = "cosmetic_weapon_spas_12",
        shortName = "SPAS",
        displayName = "Franchi SPAS-12",
        roleLabel = "SHOTGUN",
        caliber = "12 Gauge",
        specialTitle = "DRAGON'S BREATH",
        specialDesc = "Incendiary pellets ignite foes (DoT)",
        damage = 19f,
        fireInterval = 0.48f,
        bulletSpeed = 910f,
        spreadRad = 0.25f,
        pellets = 8,
        magSize = 8,
        reloadTime = 3.10f,
        effectiveRangeMeters = 45,
        range = 310f,
        recoilShake = 6.8f,
        unlockCost = 440
    ),
    AK47(
        cosmeticAssetId = "cosmetic_weapon_ak47",
        shortName = "AK47",
        displayName = "AK-47",
        roleLabel = "ASSAULT",
        caliber = "7.62×39mm",
        specialTitle = "STAGGER IMPACT",
        specialDesc = "7.62mm slugs briefly stun enemies",
        damage = 46f,
        fireInterval = 0.14f,
        bulletSpeed = 1080f,
        spreadRad = 0.064f,
        pellets = 1,
        magSize = 30,
        reloadTime = 2.35f,
        effectiveRangeMeters = 350,
        range = 535f,
        recoilShake = 3.8f,
        unlockCost = 520
    ),
    M4A1(
        cosmeticAssetId = "cosmetic_weapon_m4a1",
        shortName = "M4A1",
        displayName = "M4A1 Carbine",
        roleLabel = "ASSAULT",
        caliber = "5.56×45mm",
        specialTitle = "PRECISION OPTICS",
        specialDesc = "Extended lock & 18% crit (1.6× DMG)",
        damage = 36f,
        fireInterval = 0.105f,
        bulletSpeed = 1180f,
        spreadRad = 0.036f,
        pellets = 1,
        magSize = 30,
        reloadTime = 1.85f,
        effectiveRangeMeters = 500,
        range = 575f,
        recoilShake = 2.6f,
        unlockCost = 600
    ),
    FAMAS(
        cosmeticAssetId = "cosmetic_weapon_famas",
        shortName = "FMS",
        displayName = "FAMAS F1",
        roleLabel = "ASSAULT",
        caliber = "5.56×45mm",
        specialTitle = "HYPERBURST",
        specialDesc = "Fires 3-round rapid burst per cycle",
        damage = 38f,
        fireInterval = 0.34f,
        bulletSpeed = 1220f,
        spreadRad = 0.032f,
        pellets = 1,
        magSize = 25,
        reloadTime = 2.25f,
        effectiveRangeMeters = 300,
        range = 515f,
        recoilShake = 2.4f,
        unlockCost = 680
    ),
    M14(
        cosmeticAssetId = "cosmetic_weapon_m14",
        shortName = "M14",
        displayName = "M14 EBR",
        roleLabel = "MARKSMAN",
        caliber = "7.62×51mm",
        specialTitle = "PINPOINT CRIT",
        specialDesc = "30% crit chance for 1.8× DMG",
        damage = 68f,
        fireInterval = 0.38f,
        bulletSpeed = 1360f,
        spreadRad = 0.018f,
        pellets = 1,
        magSize = 20,
        reloadTime = 2.55f,
        effectiveRangeMeters = 800,
        range = 635f,
        recoilShake = 4.4f,
        unlockCost = 760
    ),
    P90(
        cosmeticAssetId = "cosmetic_weapon_p90",
        shortName = "P90",
        displayName = "FN P90",
        roleLabel = "PDW",
        caliber = "5.7×28mm",
        specialTitle = "SHIELD SHREDDER",
        specialDesc = "Bypasses shields • +40% vs Captains",
        damage = 27f,
        fireInterval = 0.068f,
        bulletSpeed = 1180f,
        spreadRad = 0.058f,
        pellets = 1,
        magSize = 50,
        reloadTime = 2.45f,
        effectiveRangeMeters = 200,
        range = 470f,
        recoilShake = 2.1f,
        unlockCost = 840
    ),
    M249(
        cosmeticAssetId = "cosmetic_weapon_m249",
        shortName = "SAW",
        displayName = "M249 SAW",
        roleLabel = "LMG",
        caliber = "5.56×45mm",
        specialTitle = "SUPPRESSIVE FIRE",
        specialDesc = "Slows hit enemies by 35% for 1.8s",
        damage = 35f,
        fireInterval = 0.082f,
        bulletSpeed = 1140f,
        spreadRad = 0.082f,
        pellets = 1,
        magSize = 100,
        reloadTime = 4.20f,
        effectiveRangeMeters = 700,
        range = 615f,
        recoilShake = 3.5f,
        unlockCost = 940
    ),
    BARRETT_M82(
        cosmeticAssetId = "cosmetic_weapon_barrett_m82",
        shortName = "M82",
        displayName = "Barrett M82",
        roleLabel = "SNIPER",
        caliber = ".50 BMG",
        specialTitle = "ANTI-MATERIEL",
        specialDesc = ".50 cal pierces 4 foes + shockwave",
        damage = 185f,
        fireInterval = 0.92f,
        bulletSpeed = 1660f,
        spreadRad = 0.008f,
        pellets = 1,
        magSize = 10,
        reloadTime = 3.25f,
        effectiveRangeMeters = 1800,
        range = 740f,
        recoilShake = 8.4f,
        unlockCost = 1080
    ),
    RPG7(
        cosmeticAssetId = "cosmetic_weapon_rpg7",
        shortName = "RPG",
        displayName = "RPG-7",
        roleLabel = "LAUNCHER",
        caliber = "85mm HEAT",
        specialTitle = "HE WARHEAD",
        specialDesc = "Explodes on hit in 120m AoE blast",
        damage = 260f,
        fireInterval = 1.0f,
        bulletSpeed = 680f,
        spreadRad = 0.025f,
        pellets = 1,
        magSize = 1,
        reloadTime = 2.85f,
        effectiveRangeMeters = 300,
        range = 515f,
        recoilShake = 9.0f,
        unlockCost = 1250
    ),
    MINIGUN(
        cosmeticAssetId = "cosmetic_weapon_minigun",
        shortName = "M134",
        displayName = "M134 Minigun",
        roleLabel = "HEAVY",
        caliber = "7.62×51mm",
        specialTitle = "ROTARY OVERDRIVE",
        specialDesc = "Blistering spin-up & piercing stream",
        damage = 42f,
        fireInterval = 0.062f,
        bulletSpeed = 1260f,
        spreadRad = 0.11f,
        pellets = 1,
        magSize = 200,
        reloadTime = 4.80f,
        effectiveRangeMeters = 1000,
        range = 660f,
        recoilShake = 3.1f,
        unlockCost = 1450
    );

    val isShotgun: Boolean
        get() = this == REMINGTON_870 || this == SPAS_12

    companion object {
        fun fromCosmeticAssetId(id: String): WeaponType? =
            entries.firstOrNull { it.cosmeticAssetId == id }
    }
}

enum class ObstacleKind {
    SANDBAG,
    CONCRETE,
    CONTAINER_OLIVE,
    CONTAINER_RUST,
    CONTAINER_STEEL,
    BUILDING,
    CRATE
}

enum class ObstacleStyle {
    MILITARY,
    JUNGLE_ORGANIC,
    INDUSTRIAL,
    ARCTIC_CRYO,
    RUINED_CITY,
    SECRET_LAB,
    FRONTIER_ROCK,
    MOUNTAIN_STONE,
    ALIEN_MONOLITH,
    MOTHERSHIP_BIO
}

enum class MapLaneKind {
    ASPHALT_ROAD,
    ROOT_PATH,
    RAIL_TRACK,
    ICE_FISSURE,
    RUINED_AVENUE,
    LAB_CORRIDOR,
    CANYON_TRACK,
    STONE_CAUSEWAY,
    NEURAL_BRIDGE,
    PLASMA_ARTERY
}

data class MapLane(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val kind: MapLaneKind,
    val isHorizontal: Boolean = w >= h
)

enum class MapLandmarkKind {
    HELIPAD,
    BIO_NEXUS,
    FOUNDRY_FURNACE,
    CRYO_RING,
    SUBWAY_PLAZA,
    REACTOR_CORE,
    CANYON_CRATER,
    RADAR_ARRAY,
    MONOLITH_DAIS,
    MOTHERSHIP_CORE
}

data class MapLandmark(
    val x: Float,
    val y: Float,
    val radius: Float,
    val kind: MapLandmarkKind
)

enum class ObstacleRole {
    COVER_WALL,
    COMPOUND_WALL,
    BUNKER_STRUCTURE,
    MACHINERY,
    SECURITY_AIRLOCK,
    PILLAR,
    VEHICLE_WRECK,
    ORGANIC_MASS,
    CRYSTAL_PYLON,
    SUPPLY_CRATE
}

enum class RoomFloorKind {
    CONCRETE_BUNKER,
    STEEL_GRATING,
    TILED_LAB,
    ASPHALT_DECK,
    FROZEN_ICE,
    OBSIDIAN_COURT,
    BIO_STEEL,
    MOSS_CANOPY,
    RED_ROCK_MESA,
    GRANITE_BASTION
}

data class FloorZone(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val kind: RoomFloorKind,
    val label: String = ""
)

enum class EnvPropKind {
    WRECKED_TRUCK,
    WRECKED_TANK,
    PIPE_RUN,
    FLOOR_GRATE,
    CAUTION_STRIP,
    OIL_STAIN,
    ICE_CRACK,
    SPORE_POOL,
    ROOT_TENDRIL,
    SERVER_BANK,
    BLAST_DOOR_THRESHOLD,
    REACTOR_RING,
    LANDING_LIGHT,
    RUBBLE_SCATTER
}

data class EnvProp(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val kind: EnvPropKind,
    val angleDeg: Float = 0f,
    val tintArgb: Int = 0
)

data class MinimapRect(
    val nx: Float,
    val ny: Float,
    val nw: Float,
    val nh: Float
)

enum class EnemyKind(
    val baseHp: Float,
    val speed: Float,
    val radius: Float,
    val scoreValue: Int,
    val fireCooldown: Float,
    val preferredRange: Float,
    val bossLevel: Int = 0,
    val displayName: String = "",
    val flies: Boolean = false,
    val isSciFi: Boolean = false
) {
    RIFLEMAN(65f, 155f, 25f, 100, 1.35f, 340f),
    FLANKER(48f, 242f, 23f, 130, 1.05f, 210f),
    HEAVY(165f, 108f, 32f, 250, 2.0f, 310f),
    MORTAR(85f, 102f, 27f, 220, 3.6f, 520f),
    SNIPER(58f, 118f, 24f, 240, 2.8f, 620f),
    PYRO(96f, 178f, 27f, 200, 1.45f, 195f),
    BOMBER(52f, 232f, 24f, 180, 99f, 55f),
    DRONE(74f, 210f, 23f, 230, 1.75f, 300f, flies = true),
    SHIELD_CAPTAIN(195f, 116f, 31f, 320, 2.35f, 280f),
    ROCKETEER(105f, 122f, 29f, 260, 2.95f, 460f),
    BOSS_L1(560f, 84f, 52f, 900, 1.85f, 420f, bossLevel = 1, displayName = "LV.1 IRONCLAD"),
    BOSS_L2(920f, 90f, 58f, 1500, 1.55f, 440f, bossLevel = 2, displayName = "LV.2 STORMBREAKER"),
    BOSS_L3(1450f, 96f, 66f, 2600, 1.32f, 460f, bossLevel = 3, displayName = "LV.3 DREADNOUGHT"),

    // 10 distinct fictional sci-fi archetypes introduced gradually across progression
    PULSE(88f, 128f, 26f, 210, 3.25f, 250f, displayName = "PULSE CASTER", isSciFi = true),
    ORB(82f, 118f, 25f, 195, 2.35f, 380f, displayName = "ORB WEAVER", isSciFi = true),
    SPARK(76f, 158f, 24f, 225, 2.25f, 355f, displayName = "SPARK COIL", isSciFi = true),
    GLYPH(92f, 110f, 26f, 245, 3.70f, 440f, displayName = "GLYPH SCRIBE", isSciFi = true),
    MIST(98f, 122f, 27f, 235, 3.90f, 310f, displayName = "MIST ALCHEMIST", isSciFi = true),
    BOUNCE(86f, 146f, 25f, 220, 2.40f, 370f, displayName = "BOUNCE STRIKER", isSciFi = true),
    ARC(94f, 174f, 25f, 240, 2.15f, 270f, displayName = "ARC BLADE", isSciFi = true),
    SPLIT(88f, 134f, 26f, 250, 2.60f, 410f, displayName = "SPLIT PRISM", isSciFi = true),
    WISP(74f, 162f, 23f, 235, 2.70f, 390f, displayName = "WISP KEEPER", isSciFi = true),
    NOVA(132f, 102f, 30f, 310, 4.45f, 290f, displayName = "NOVA WARDEN", isSciFi = true);

    val isBoss: Boolean get() = bossLevel > 0
}

enum class PickupKind {
    MEDKIT,
    SHIELD,
    GRENADE,
    OVERCHARGE
}

data class Obstacle(
    val id: Int,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val kind: ObstacleKind,
    var hp: Float = 9999f,
    val maxHp: Float = 9999f,
    val destructible: Boolean = false,
    val blocksBullets: Boolean = true,
    var hitFlash: Float = 0f,
    val style: ObstacleStyle = ObstacleStyle.MILITARY,
    val role: ObstacleRole = ObstacleRole.COVER_WALL
)

data class GroundPatch(
    val x: Float,
    val y: Float,
    val rx: Float,
    val ry: Float,
    val rotation: Float,
    val isDark: Boolean,
    val isScrub: Boolean = false
)

data class ScorchDecal(
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float = 0.85f,
    val rotation: Float = 0f,
    var emberLife: Float = 0f,
    val maxEmberLife: Float = 4.5f
)

data class SmokePlume(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    val growRate: Float,
    var life: Float,
    val maxLife: Float,
    val isDark: Boolean
)

data class AmbientDust(
    var nx: Float, // normalized screen 0..1
    var ny: Float,
    val speedX: Float,
    val speedY: Float,
    val size: Float,
    val alpha: Float,
    val isEmber: Boolean
)

data class ShellCasing(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var spin: Float,
    var life: Float,
    val isShotgun: Boolean
)

data class PlayerState(
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var aimAngle: Float = 0f,
    var bodyAngle: Float = 0f,
    var radius: Float = 26f,
    var hp: Float = 100f,
    var maxHp: Float = 100f,
    var shield: Float = 40f,
    var maxShield: Float = 60f,
    var weapon: WeaponType = WeaponType.PISTOL,
    val ammoInMag: IntArray = IntArray(WeaponType.entries.size) { WeaponType.entries[it].magSize },
    var reloadTimer: Float = 0f,
    var fireTimer: Float = 0f,
    var muzzleFlashTimer: Float = 0f,
    var grenades: Int = 3,
    var maxGrenades: Int = 6,
    var dashTimer: Float = 0f,
    var dashCooldown: Float = 0f,
    var dashDirX: Float = 1f,
    var dashDirY: Float = 0f,
    var walkPhase: Float = 0f,
    var recoilOffset: Float = 0f,
    var hitFlash: Float = 0f,
    var overchargeTimer: Float = 0f,
    var invulnTimer: Float = 0f,
    var timeSinceLastHit: Float = 10f,
    var burstRemaining: Int = 0,
    var burstTimer: Float = 0f,
    var shotCounter: Int = 0,
    var rapidHitStacks: Int = 0,
    var rapidHitTimer: Float = 0f,
    var idlePhase: Float = 0f,
    var moveBlend: Float = 0f,
    var shootAnimTimer: Float = 0f,
    var collectAnimTimer: Float = 0f,
    var collectAnimKind: Int = 0,
    var hurtAnimTimer: Float = 0f,
    var hurtDirX: Float = -1f,
    var hurtDirY: Float = 0f
) {
    fun currentAmmo(): Int = ammoInMag[weapon.ordinal]
    fun setCurrentAmmo(value: Int) {
        ammoInMag[weapon.ordinal] = value
    }
}

data class EnemyEntity(
    val id: Int,
    val kind: EnemyKind,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var bodyAngle: Float = 0f,
    var aimAngle: Float = 0f,
    var hp: Float,
    val maxHp: Float,
    var fireTimer: Float,
    var burstRemaining: Int = 0,
    var burstTimer: Float = 0f,
    var walkPhase: Float = 0f,
    var hitFlash: Float = 0f,
    var muzzleFlashTimer: Float = 0f,
    var strafeSign: Float = 1f,
    var strafeTimer: Float = 1.5f,
    val waveTier: Int = 1,
    var chargeTimer: Float = 0f,
    var specialTimer: Float = 0f,
    var burnTimer: Float = 0f,
    var burnDps: Float = 0f,
    var slowTimer: Float = 0f,
    var stunTimer: Float = 0f,
    var isPriorityTarget: Boolean = false
)

data class SpawnFlare(
    val x: Float,
    val y: Float,
    var life: Float,
    val maxLife: Float,
    val radius: Float
)

data class Bullet(
    var x: Float,
    var y: Float,
    var prevX: Float,
    var prevY: Float,
    var vx: Float,
    var vy: Float,
    val damage: Float,
    val fromPlayer: Boolean,
    var life: Float,
    // 0 player amber, 1 enemy red, 2 heavy shell, 3 overcharge cyan,
    // 4 sniper laser slug, 5 pyro flame, 6 drone plasma, 7 homing rocket, 8 shockwave orb,
    // 9 incendiary orange, 10 player RPG rocket,
    // 11 sci-fi orb, 12 spark zigzag, 13 bounce orb, 14 crescent arc, 15 split prism, 16 homing wisp
    val colorType: Int = 0,
    val radius: Float = 4f,
    val homing: Boolean = false,
    var pierceRemaining: Int = 0,
    val hitEnemyIds: MutableSet<Int> = mutableSetOf(),
    val explosiveRadius: Float = 0f,
    val armorBonusMult: Float = 1f,
    val shieldBypass: Boolean = false,
    val burnDps: Float = 0f,
    val slowDuration: Float = 0f,
    val stunDuration: Float = 0f,
    val knockbackMult: Float = 1f,
    val critChance: Float = 0f,
    val critMultiplier: Float = 1.6f,
    val triggerMicroShockwave: Boolean = false,
    val grantsStormStack: Boolean = false,
    val originX: Float = x,
    val originY: Float = y,
    val maxRange: Float = 0f,
    // Optional fictional sci-fi projectile behavior fields (runtime transient, zero save impact)
    val zigzagAmp: Float = 0f,
    val zigzagFreq: Float = 0f,
    var zigzagPhase: Float = 0f,
    var baseDirX: Float = 0f,
    var baseDirY: Float = 0f,
    var bouncesRemaining: Int = 0,
    var splitRemaining: Int = 0,
    var splitDelay: Float = 0f,
    val turnRate: Float = 1.55f,
    val arcHalfAngle: Float = 0f,
    var age: Float = 0f
)

data class GrenadeEntity(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var z: Float = 10f,
    var vz: Float = 240f,
    var fuse: Float = 1.25f,
    val maxFuse: Float = 1.25f,
    var spin: Float = 0f
)

data class MortarStrike(
    val x: Float,
    val y: Float,
    var timer: Float,
    val duration: Float,
    val radius: Float,
    val damage: Float = 34f
)

enum class SciFiFieldKind {
    PULSE_RING,
    GLYPH_FIELD,
    MIST_CLOUD,
    NOVA_PULSE
}

/**
 * Bounded runtime-only fictional sci-fi area/ring/field hazard with clear telegraphing
 * and fair reaction windows before dealing damage.
 */
data class SciFiFieldEffect(
    val id: Int,
    val kind: SciFiFieldKind,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    val maxRadius: Float,
    var currentRadius: Float = 0f,
    val ringThickness: Float = 22f,
    var telegraphTimer: Float,
    val telegraphDuration: Float,
    var activeTimer: Float,
    val activeDuration: Float,
    val damage: Float,
    var tickTimer: Float = 0f,
    var hitPlayer: Boolean = false,
    val phaseOffset: Float = 0f
)

data class ExplosionEffect(
    val x: Float,
    val y: Float,
    val maxRadius: Float,
    var age: Float = 0f,
    val duration: Float = 0.62f,
    val isHeavy: Boolean = true
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val size: Float,
    val kind: Int, // 0 spark, 1 dust/sand, 2 smoke, 3 debris/wood, 4 blood/hit, 5 heal, 6 ember, 7 confetti ribbon, 8 celebration sparkle
    var rotation: Float = 0f,
    var spin: Float = 0f,
    val colorVariant: Int = 0
)

data class FloatingText(
    var x: Float,
    var y: Float,
    val text: String,
    var life: Float,
    val maxLife: Float,
    val colorType: Int // 0 dmg white, 1 crit amber, 2 heal green, 3 pickup cyan, 4 combo
)

data class Pickup(
    val id: Int,
    val x: Float,
    val y: Float,
    val kind: PickupKind,
    var life: Float = 20f,
    var bobPhase: Float = 0f
)

data class MinimapBlip(
    val nx: Float,
    val ny: Float,
    val isBoss: Boolean = false,
    val isPickup: Boolean = false,
    val isPriorityTarget: Boolean = false,
    val isOffscreen: Boolean = false,
    val isHeavyTank: Boolean = false,
    val isArtillery: Boolean = false
)

enum class GameSoundEvent {
    RIFLE_SHOT,
    SHOTGUN_SHOT,
    SMG_SHOT,
    ENEMY_SHOT,
    EXPLOSION,
    HIT_MARKER,
    ENEMY_DOWN,
    PLAYER_HIT,
    PICKUP,
    DASH,
    RELOAD,
    WAVE_START,
    GRENADE_THROW,
    SCIFI_PULSE,
    SCIFI_ORB,
    SCIFI_SPARK,
    SCIFI_GLYPH,
    SCIFI_MIST,
    SCIFI_BOUNCE,
    SCIFI_ARC,
    SCIFI_SPLIT,
    SCIFI_WISP,
    SCIFI_NOVA
}

@Immutable
data class HudSnapshot(
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val shield: Float = 40f,
    val maxShield: Float = 60f,
    val score: Int = 0,
    val bestScore: Int = 0,
    val wave: Int = 1,
    val enemiesRemaining: Int = 0,
    val kills: Int = 0,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val comboProgress: Float = 0f,
    val weapon: WeaponType = WeaponType.PISTOL,
    val ammo: Int = 17,
    val maxAmmo: Int = 17,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val reloadRemainingSeconds: Float = 0f,
    val grenades: Int = 3,
    val dashReadyRatio: Float = 1f,
    val overchargeRatio: Float = 0f,
    val accuracyPercent: Int = 100,
    val hasTargetLock: Boolean = false,
    val chapterNumber: Int = 1,
    val chapterTitle: String = "THE FALLEN OUTPOST",
    val stageNumber: Int = 1,
    val stageName: String = "",
    val stageLocation: String = "",
    val stageBriefing: String = "",
    val chapterEndingTransmission: String = "",
    val nextChapterHint: String = "",
    val mapThemeDisplayName: String = "DESERT OUTPOST",
    val isBossStage: Boolean = false,
    val bossLevel: Int = 0,
    val activeBossName: String? = null,
    val activeBossLevel: Int = 0,
    val activeBossHpRatio: Float = 0f,
    val stageTotalEnemies: Int = 48,
    val stageDefeatedEnemies: Int = 0,
    val currentWaveNumber: Int = 1,
    val totalWaves: Int = 4,
    val waveEnemiesEntered: Int = 0,
    val waveEnemyCap: Int = 12,
    val waveEnemiesRemaining: Int = 12,
    val stageEnemiesRemaining: Int = 48,
    val stageElapsedSeconds: Float = 0f,
    val stageTimeRemainingSeconds: Float = 480f,
    val stageDurationSeconds: Float = 480f,
    val waitingForNextWave: Boolean = false,
    val nextWaveInSeconds: Float = 0f,
    val failureReason: String? = null,
    val earnedStars: Int = 0,
    val hpPercentLeft: Int = 100,
    val isChapterFinale: Boolean = false,
    val hasNextStage: Boolean = true,
    val waveBannerText: String? = null,
    val waveBannerAlpha: Float = 0f,
    val isNewBest: Boolean = false,
    val playerNormX: Float = 0.5f,
    val playerNormY: Float = 0.5f,
    val playerAimAngle: Float = 0f,
    val playerBodyAngle: Float = 0f,
    val cameraViewNormLeft: Float = 0f,
    val cameraViewNormTop: Float = 0f,
    val cameraViewNormRight: Float = 1f,
    val cameraViewNormBottom: Float = 1f,
    val worldWidth: Float = SandboxWorldConfig.DEFAULT_WIDTH,
    val worldHeight: Float = SandboxWorldConfig.DEFAULT_HEIGHT,
    val viewportWorldWidth: Float = 892f,
    val viewportWorldHeight: Float = 502f,
    val localMinimapSpanMultiplier: Float = MinimapViewportMath.DEFAULT_LOCAL_SPAN_MULTIPLIER,
    val minimapBlips: List<MinimapBlip> = emptyList(),
    val minimapFloors: List<MinimapRect> = emptyList(),
    val minimapLanes: List<MinimapRect> = emptyList(),
    val minimapObstacles: List<MinimapRect> = emptyList(),
    val credits: Int = 150,
    val gems: Int = ProgressionSystem.STARTING_GEMS,
    val earnedCredits: Int = 0,
    val earnedXp: Int = 0,
    val earnedGems: Int = 0,
    val playerLevel: Int = 1,
    val levelsGained: Int = 0,
    val combatPower: Int = 0,
    val earnedGearCount: Int = 0,
    val reserveMedPacks: Int = 0,
    val armorMitigationPercent: Int = 0,
    val isPlayerDying: Boolean = false,
    val isPlayerCelebrating: Boolean = false,
    val missionType: MissionType = MissionType.ELIMINATION,
    val missionTitle: String = "SECTOR SWEEP",
    val missionObjectivePrompt: String = "Eliminate all hostile forces across all combat waves",
    val missionProgressText: String = "",
    val missionProgressRatio: Float = 0f,
    val hvtKilledCount: Int = 0,
    val hvtTargetCount: Int = 0,
    val hvtRemainingCount: Int = 0,
    val stage1Exploration: Stage1ExplorationHud? = null,
    val sandboxExploration: SandboxExplorationHud? = null,
    val cosmeticPreviewWeapon: WeaponType? = null,
    val isSandboxTestRun: Boolean = false,
    val frameTick: Long = 0L
) {
    val activeHeldVisualWeapon: WeaponType
        get() = cosmeticPreviewWeapon ?: weapon

    val activeCosmeticAssetId: String
        get() = activeHeldVisualWeapon.cosmeticAssetId
}

@Immutable
data class Stage1SectorBlip(
    val id: String,
    val name: String,
    val nx: Float,
    val ny: Float,
    val discovered: Boolean,
    val persisted: Boolean
)

@Immutable
data class Stage1ExplorationHud(
    val sectors: List<Stage1SectorBlip>,
    val fogCols: Int,
    val fogRows: Int,
    val fogRevealed: List<Boolean>,
    val discoveredCount: Int,
    val totalSectors: Int,
    val exploredPercent: Int,
    val discoveryToastText: String? = null,
    val discoveryToastAlpha: Float = 0f
)

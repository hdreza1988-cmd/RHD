package com.example.game

import androidx.compose.runtime.Immutable

@Immutable
data class ChapterNarrative(
    val title: String,
    val environmentSummary: String,
    val theaterBrief: String,
    val storyArc: String,
    val endingTransmission: String,
    val nextChapterHint: String,
    val bossNames: List<String>, // size 3 for stages 5, 10, 15
    val bossEncounterBriefs: List<String>,
    val stageNames: List<String>, // size 15 unique per chapter
    val locations: List<String>, // size 15 chapter-specific locations
    val stageBriefings: List<String>, // size 15 concise stage briefings
    val stageObjectives: List<String> // size 15 narrative objectives
)

object CampaignStoryCatalog {
    val chapters: List<ChapterNarrative> = listOf(
        // CHAPTER 1 — DESERT_MILITARY
        ChapterNarrative(
            title = "THE FALLEN OUTPOST",
            environmentSummary = "Scorched desert forward base with bombed bunkers, radar pylons, sandbag trenches, and burning vehicle pads.",
            theaterBrief = "First-contact defense line severed. Reclaim Outpost Seven and trace the anomaly surge.",
            storyArc = "Humanity's desert garrison went silent moments after Project Nemesis fired. Survive the initial breach and expose what overran the perimeter.",
            endingTransmission = "Outpost relay restored. A high-frequency biological signal originates beyond the ridge inside the overgrown jungle basin.",
            nextChapterHint = "NEXT: THE LIVING JUNGLE",
            bossNames = listOf("Outpost Commander", "Siege Brute", "Signal Keeper"),
            bossEncounterBriefs = listOf(
                "Corrupted garrison commander coordinating perimeter ambush squads.",
                "Armored breach titan smashing through the depot defensive barricades.",
                "Bioluminescent relay sentinel transmitting invasion coordinates out of the base."
            ),
            stageNames = listOf(
                "Broken Perimeter", "Gatehouse Dust", "Silent Watchtower", "Motor Pool Breach", "Command Bunker",
                "Shattered Convoy", "Drywell Trench", "Ordnance Alley", "Fuel Yard Collapse", "Siege Wall",
                "Scorched Tarmac", "Relay Trench", "Radar Ridge", "Blackbox Vault", "The Dead Dish"
            ),
            locations = listOf(
                "South Gate Sector", "East Barrier Road", "Observation Post 4", "Depot Motor Pool", "Bunker HQ Courtyard",
                "Highway Mile 12", "West Drainage Ditch", "Munitions Row", "JP-8 Tank Farm", "Inner Blast Wall",
                "Landing Strip Alpha", "Comms Conduit Trench", "North Radar Knolls", "Command Archive", "Primary Relay Array"
            ),
            stageBriefings = listOf(
                "Hold the shattered main gate as unidentified shock troops pour through the breach.",
                "Sweep the dust-choked entrance lane and re-establish a secure firing line.",
                "Investigate the darkened watchtower overlooking the south approach road.",
                "Clear the wrecked motor pool before armored reinforcements seal the exit.",
                "A rogue Outpost Commander has fortified the command bunker. Neutralize him.",
                "Push past burned supply trucks carrying traces of unfamiliar blue residue.",
                "Hold the drywell trenches against fast flanking patrols closing from two sides.",
                "Cut through munitions row to recover intact anti-armor ordnance crates.",
                "Suppress hostile squads igniting the fuel yard around your only escape route.",
                "Break the Siege Brute hammering through the base's last fortified wall.",
                "Cross the cratered airstrip under relentless aerial and mortar pressure.",
                "Trace the humming underground cable along the collapsed relay trench.",
                "Seize the northern ridge where foreign transmitters override human frequencies.",
                "Extract survivor logs confirming an unauthorized test under Project Nemesis.",
                "Destroy the Signal Keeper broadcasting Earth's defensive layout to the jungle."
            ),
            stageObjectives = listOf(
                "Eliminate breaching hostiles at the South Gate.",
                "Hold the outer road against early scout waves.",
                "Neutralize watchtower scouts and spotters.",
                "Survive until air-recon pinpoints the bunker.",
                "Defeat Outpost Commander and clear escort forces.",
                "Clear the ambush along the burned convoy lane.",
                "Defend the drywell trench perimeter.",
                "Eliminate ordnance squad leaders hiding in cover.",
                "Endure incoming fire across the burning fuel yard.",
                "Defeat Siege Brute and stabilize the blast wall.",
                "Secure the scorched tarmac corridor.",
                "Hold the conduit trench during relay sync.",
                "Eliminate hostile relay technicians on the ridge.",
                "Survive extraction download at the blackbox vault.",
                "Defeat Signal Keeper and trace the jungle signal."
            )
        ),

        // CHAPTER 2 — ALIEN_JUNGLE
        ChapterNarrative(
            title = "THE LIVING JUNGLE",
            environmentSummary = "Dense mutated rainforest choked with giant roots, organic barriers, bioluminescent spore pools, and parasitic nests.",
            theaterBrief = "Alien flora has consumed the valley overnight. Cut through the hive canopy and burn its heart.",
            storyArc = "The jungle is no longer terrestrial—roots pulse like veins beneath the soil, feeding giant biological nests wired into a single hostile network.",
            endingTransmission = "Hive core destroyed. Bio-conduits split beneath the bedrock and converge straight into the industrial ironworks to the north.",
            nextChapterHint = "NEXT: THE IRON GRAVEYARD",
            bossNames = listOf("Thorn Guardian", "Brood Matriarch", "Hive Mother"),
            bossEncounterBriefs = listOf(
                "Razor-armored flora sentinel shielding the outer spore sanctuary.",
                "Colossal spawning beast commanding relentless packs from deep burrow nests.",
                "Apex biological node anchoring the entire jungle transformation network."
            ),
            stageNames = listOf(
                "Spore Line", "Root Snare", "Mossy Sinkhole", "Canopy Ambush", "Thorn Sanctum",
                "Venom Creek", "Bark Barricade", "Mycelium Trail", "Overgrown Wreck", "Brood Hollow",
                "Biolume Crossing", "Tendril Maze", "Sap Caldera", "Parasite Ridge", "Heart of the Hive"
            ),
            locations = listOf(
                "Outer Growth Zone", "Strangled Highway", "Sunken Canopy Basin", "High Vine Corridor", "Outer Nest Clearing",
                "Acidic Riverbed", "Living Timber Wall", "Fungal Path East", "Crashed Recon Chopper", "Lower Spawning Pit",
                "Glowing Marsh Ford", "Twisted Root Labyrinth", "Boiling Resin Pool", "Upper Hive Cliff", "Central Bio-Nexus"
            ),
            stageBriefings = listOf(
                "Enter the mutated perimeter where desert sand ends and pulsating vines begin.",
                "Resist fast flankers surging between towering intertwined root walls.",
                "Locate the missing scout beacons swallowed by the glowing sinkhole.",
                "Withstand overhead drone strikes beneath the dense glowing canopy.",
                "Breach the outer nest clearing and eliminate the armored Thorn Guardian.",
                "Cross the toxic creek before rising spore clouds seal the passage.",
                "Hold your ground behind hardening bark walls as hive swarms rush forward.",
                "Hunt elite bio-scouts guarding the fungal arteries feeding the inner valley.",
                "Survive waves around a downed chopper while pulling its aerial hive map.",
                "Descend into the spawning pit to destroy the Brood Matriarch.",
                "Advance across luminescent marsh bridges linking three swollen spore pods.",
                "Hold the center clearing of the root labyrinth as enemies encircle you.",
                "Eliminate brood tenders stabilizing the resin caldera's thermal pulse.",
                "Endure toxic artillery while climbing toward the upper nest chamber.",
                "Slay the Hive Mother to sever the rainforest's connection to the network."
            ),
            stageObjectives = listOf(
                "Clear the overgrown treeline perimeter.",
                "Hold the root corridor against swarm rushes.",
                "Eliminate spore-marked priority targets.",
                "Survive canopy sweeps until fog clears.",
                "Defeat Thorn Guardian inside the outer clearing.",
                "Purge hostile scouts along the creek bank.",
                "Defend the barricaded bark choke point.",
                "Eliminate bio-node tenders on the trail.",
                "Survive ambush while recovering flight data.",
                "Defeat Brood Matriarch in the spawning pit.",
                "Secure the glowing marsh crossing.",
                "Hold the labyrinth hub under encirclement.",
                "Eliminate caldera defenders before eruption.",
                "Endure ridge fire until the nexus opens.",
                "Defeat Hive Mother and sever the hive link."
            )
        ),

        // CHAPTER 3 — INDUSTRIAL_COMPLEX
        ChapterNarrative(
            title = "THE IRON GRAVEYARD",
            environmentSummary = "Ruined steel foundry filled with rail tracks, rusted gantries, scrapyard machinery, smelter pits, and oil-slick yards.",
            theaterBrief = "Alien bio-metal is being forged inside abandoned factories. Shut down the foundry before a mechanical horde marches.",
            storyArc = "Inside the skeletal ironworks, fallen machinery is fused with organic muscle—assembling armored war machines powered by the alien pulse.",
            endingTransmission = "Smelter reactors offline. Encrypted shipment logs show raw alloy cores were hauled north to an Arctic research station.",
            nextChapterHint = "NEXT: FROZEN SILENCE",
            bossNames = listOf("Steel Ravager", "Furnace Beast", "Iron Colossus"),
            bossEncounterBriefs = listOf(
                "Scrap-forged war engine patrolling the freight rail yard.",
                "Superheated molten juggernaut emerging from Foundry Pit 3.",
                "Towering cyber-organic dreadnought commanding the main smelter hall."
            ),
            stageNames = listOf(
                "Rusted Switchyard", "Gantry Line", "Scrap Heap", "Slag Spillway", "Railbreaker Dock",
                "Press Room Four", "Oil Drum Alley", "Assembly Vein", "Boiler Rupture", "Smelter Core",
                "Crane Shadow", "Turbine Pit", "Foundry Bridge", "Quench Basin", "The Molten Throne"
            ),
            locations = listOf(
                "South Freight Rails", "Overhead Conveyor Bay", "Crusher Yard", "Cooling Runoff Canal", "Loading Dock 9",
                "Heavy Stamping Wing", "Storage Drum Lane", "Automated Weld Line", "Sub-Boiler Deck", "Blast Furnace Arena",
                "Harbor Gantry East", "Power Generator Well", "Iron Overpass", "Water Cooling Trench", "Main Foundry Floor"
            ),
            stageBriefings = listOf(
                "Fight through corroded railcars converted into alien troop drop lanes.",
                "Hold the narrow gantry lane as mechanical patrols sweep the lower tracks.",
                "Track down scavengers stripping military steel to armor fresh units.",
                "Survive crossfire beside overflowing slag channels radiating intense heat.",
                "Crush the Steel Ravager prowling Loading Dock 9.",
                "Clear the deafening stamping wing filled with heavy cover and blind corners.",
                "Defend the fuel drum corridor before incendiary rounds spark a chain blast.",
                "Neutralize foreman drones directing rapid chassis assembly.",
                "Endure pressure-valve bursts and incoming mortar fire in the boiler deck.",
                "Face the Furnace Beast roaring out of the blast furnace chamber.",
                "Cross the shadow of towering cranes swept by automated laser sightlines.",
                "Hold the turbine well until the coolant backup generators disengage.",
                "Eliminate armored overseers holding the elevated foundry bridge.",
                "Survive steaming crossfire inside the flooded quench basin.",
                "Bring down the Iron Colossus and halt the foundry's alien forge."
            ),
            stageObjectives = listOf(
                "Clear hostile forces from the freight yard.",
                "Hold the gantry approach lane.",
                "Eliminate scrapyard logistics captains.",
                "Survive slag-side mortar barrages.",
                "Defeat Steel Ravager at the rail dock.",
                "Sweep heavy units from Press Room Four.",
                "Defend the volatile oil drum corridor.",
                "Eliminate drones overseeing assembly.",
                "Endure steam bursts and siege pressure.",
                "Defeat Furnace Beast in the smelter pit.",
                "Clear the crane staging perimeter.",
                "Hold the turbine well during shutdown.",
                "Eliminate bridge security commanders.",
                "Survive extraction across the quench basin.",
                "Defeat Iron Colossus on the main floor."
            )
        ),

        // CHAPTER 4 — ARCTIC_RESEARCH
        ChapterNarrative(
            title = "FROZEN SILENCE",
            environmentSummary = "Blizzard-swept polar research facility carved from blue glaciers, cracked ice shelves, cryo tubes, and snow-buried labs.",
            theaterBrief = "Humanity's earliest containment site lies frozen beneath the storm. Recover the cryo records before the ice cracks.",
            storyArc = "Long before the invasion, scientists extracted a dormant alien sample from beneath this glacier. Its vault is torn open from the inside.",
            endingTransmission = "Glacier vault logs recovered. The active sample was airlifted to the capital's metro network before communication failed.",
            nextChapterHint = "NEXT: CITY OF ASHES",
            bossNames = listOf("Frost Stalker", "Cryo Titan", "The Frostborn"),
            bossEncounterBriefs = listOf(
                "Swift glacial predator hunting across low-visibility ice lanes.",
                "Sub-zero armored behemoth venting freezing shockwave blasts.",
                "Ancient awakened entity emerging from the shattered ice vault."
            ),
            stageNames = listOf(
                "Whiteout Landing", "Glacier Cut", "Frostbite Tent", "Snowcat Grave", "Ice Shelf Lair",
                "Cryo Hallway", "Subzero Shaft", "Borehole Rig", "Permafrost Lock", "Vault Zero",
                "Aurora Ridge", "Thermal Vent", "Frozen Conduit", "Broken Observatory", "The Deep Freeze"
            ),
            locations = listOf(
                "Polar Drop Zone", "West Crevasse Pass", "Base Camp Alpha", "Buried Transport Yard", "Shelf Edge Arena",
                "Cryogenics Wing B", "Elevator Abyss", "Core Drilling Site", "Airlock Chamber", "Sub-Ice Vault Zero",
                "North Magnetic Peak", "Geothermal Pump Room", "Power Line Ravine", "Dome Station 2", "Primary Ice Cavern"
            ),
            stageBriefings = listOf(
                "Push through blinding snow toward the dead beacon of Polar Camp Alpha.",
                "Hold the narrow crevasse pass while flankers slide down glacier walls.",
                "Eliminate thermal-masked trackers circling the abandoned camp tents.",
                "Survive gale-force winds around snow-entombed supply transports.",
                "Hunt down the Frost Stalker across the exposed glacier shelf.",
                "Breach the shattered cryo hallway where frozen containment pods lie empty.",
                "Defend the elevator shaft as airborne drones drop through the opening.",
                "Neutralize research defenders guarding the deep core drill.",
                "Endure bitter cold and mortar volleys while breaching Permafrost Lock.",
                "Confront the Cryo Titan shattering the floor of Vault Zero.",
                "Battle along the glowing ridge where magnetic interference scrambles comms.",
                "Hold the steaming thermal vents before your suit heaters fail.",
                "Eliminate cryo-armored captains controlling the station power relay.",
                "Survive collapse tremors inside the shattered glass observatory.",
                "Destroy The Frostborn rising from the original excavation fissure."
            ),
            stageObjectives = listOf(
                "Clear hostiles guarding the drop zone.",
                "Hold the narrow glacier pass.",
                "Eliminate thermal-cloaked camp trackers.",
                "Survive storm surges at the transport yard.",
                "Defeat Frost Stalker on the ice shelf.",
                "Sweep the ruptured cryo corridor.",
                "Defend the subzero shaft perimeter.",
                "Eliminate drill-site security leaders.",
                "Endure the assault until airlock opens.",
                "Defeat Cryo Titan inside Vault Zero.",
                "Clear the aurora relay ridge.",
                "Hold the geothermal vent clearing.",
                "Eliminate conduit power commanders.",
                "Survive tremors in the observatory.",
                "Defeat The Frostborn in the deep cavern."
            )
        ),

        // CHAPTER 5 — RUINED_CITY
        ChapterNarrative(
            title = "CITY OF ASHES",
            environmentSummary = "Bombed-out metropolitan district with collapsed avenues, subway grates, civilian barricades, burned towers, and rubble plazas.",
            theaterBrief = "The capital has fallen to smoke and silence. Fight street by street to reach the black-site entrance beneath Central Plaza.",
            storyArc = "Broken emergency broadcasts echo across empty skyscrapers. Beneath the ruined civic center lies the elevator down to Project Nemesis itself.",
            endingTransmission = "Blast doors unlocked beneath Central Plaza. Project Nemesis is real, operational, and active three hundred meters underground.",
            nextChapterHint = "NEXT: PROJECT NEMESIS",
            bossNames = listOf("The Butcher", "Security Overlord", "The Executioner"),
            bossEncounterBriefs = listOf(
                "Brutal shock-trooper harvesting fallen squads in the ruined market.",
                "Tactical defense AI drone-titan locking down the municipal boulevard.",
                "Relentless armored enforcer guarding the buried black-site shaft."
            ),
            stageNames = listOf(
                "Ash Boulevard", "Collapsed Overpass", "Subway Mouth", "Empty Market", "Butcher's Block",
                "Hospital Courtyard", "Glass Canyon", "Barricade Row", "Precinct Siege", "Iron Boulevard",
                "Memorial Square", "Tunnel Exit", "Broadcast Spire", "Shattered Atrium", "Black-Site Gate"
            ),
            locations = listOf(
                "First Avenue South", "Highway Bridge Wreck", "Line 3 Station", "Old Civic Bazaar", "Crossroad Plaza",
                "Mercy General Yard", "Financial Tower Alley", "Civilian Checkpoint", "Central Police Block", "Downtown Sector 6",
                "Fallen Heroes Park", "Metro Service Vault", "Radio Tower Rooftop", "City Hall Lobby", "Sub-Basement Entry"
            ),
            stageBriefings = listOf(
                "Advance down ash-choked avenues littered with abandoned evacuation buses.",
                "Hold the crumbled overpass ramp against waves pouring out of the wreckage.",
                "Eliminate ambush teams rising from the dark Line 3 subway entrance.",
                "Survive close-quarters pressure across the ruined civilian bazaar.",
                "Take down The Butcher hunting survivors through Crossroad Plaza.",
                "Clear the makeshift triage courtyard where distress flares still blink.",
                "Hold the skyscraper alley under echoing sniper fire and falling debris.",
                "Neutralize enemy enforcers locking down civilian shelter barricades.",
                "Endure sustained siege inside the blown-out municipal precinct.",
                "Destroy the Security Overlord dominating Downtown Sector 6.",
                "Fight across ash-dusted statues toward the hidden black-site coordinates.",
                "Hold the flooded metro service vault while decrypting elevator codes.",
                "Eliminate signal hijackers occupying the toppled broadcast spire.",
                "Survive ruthless shockwaves inside the shattered marble atrium.",
                "Defeat The Executioner sealing the descent gate to Project Nemesis."
            ),
            stageObjectives = listOf(
                "Clear hostile patrols on Ash Boulevard.",
                "Hold the collapsed overpass flank.",
                "Eliminate subway ambush commanders.",
                "Survive market encirclement waves.",
                "Defeat The Butcher in Crossroad Plaza.",
                "Secure the ruined hospital courtyard.",
                "Defend the glass canyon corridor.",
                "Eliminate barricade squad leaders.",
                "Endure siege pressure at the precinct.",
                "Defeat Security Overlord on the avenue.",
                "Clear the memorial square approach.",
                "Hold the metro vault during decryption.",
                "Eliminate broadcast spire operators.",
                "Survive final atrium breach waves.",
                "Defeat The Executioner at the gate."
            )
        ),

        // CHAPTER 6 — SECRET_LABORATORY
        ChapterNarrative(
            title = "PROJECT NEMESIS",
            environmentSummary = "Sterile underground black-site packed with glass containment chambers, reactor rings, security airlocks, and bio-hazard labs.",
            theaterBrief = "Humanity's darkest secret awaits underground. Expose the experiments and shatter the Nemesis core.",
            storyArc = "Archive screens reveal humanity didn't stumble onto the alien signal—Project Nemesis forced the bridge open to weaponize its energy.",
            endingTransmission = "Nemesis core destabilized—but the dimensional tether wasn't severed. Emergency telemetry shows a massive desert breach opening outward.",
            nextChapterHint = "NEXT: THE LOST FRONTIER",
            bossNames = listOf("The Abomination", "Nemesis Prototype", "The Nemesis Prime"),
            bossEncounterBriefs = listOf(
                "Failed spliced organism roaming freely through Containment Wing C.",
                "Cybernetic test weapon combining human ordnance with alien tissue.",
                "Perfected living conduit sustaining the underground energy rift."
            ),
            stageNames = listOf(
                "Decontamination", "Observation Deck", "Splicing Ward", "Broken Glassway", "Containment C",
                "Server Vault", "Specimen Hall", "Cooling Ring", "Hazard Lockout", "Test Arena B",
                "Core Access", "Archive Terminal", "Bio-Turbine", "Tether Chamber", "Nemesis Prime"
            ),
            locations = listOf(
                "Entry Airlock 01", "Upper Gallery Wing", "Genetics Bay 4", "Fractured Lab Bridge", "Cell Block C",
                "Classified Data Core", "Stasis Corridor", "Reactor Coolant Halo", "Blast Seal Sector", "Weapons Proving Floor",
                "Sub-Level 9 Lift", "Executive Terminal", "Energy Intake Bay", "Rift Containment Ring", "Project Nemesis Core"
            ),
            stageBriefings = listOf(
                "Enter the white-tiled airlock still stained with warning strobe light.",
                "Hold the glass gallery as mutated lab guards sprint down both stairs.",
                "Eliminate lead bio-subjects escaping from the cracked genetics bay.",
                "Survive alarm-triggered turrets and flankers along the glass bridge.",
                "Terminate The Abomination loose inside Containment Wing C.",
                "Clear automated defenders shielding the classified project server vault.",
                "Defend the stasis corridor lined with glowing suspended specimens.",
                "Eliminate rogue engineers attempting to stabilize the reactor ring.",
                "Endure toxic venting waves during the automated bio-hazard lockout.",
                "Overpower the Nemesis Prototype inside the weapons proving arena.",
                "Push through sub-level security barricades toward the primary rift.",
                "Hold the executive terminal while uncovering who authorized activation.",
                "Eliminate armored conduits guarding the pulsing energy intake bay.",
                "Survive intense rift surges inside the outer tether chamber.",
                "Defeat The Nemesis Prime to crash the underground facility."
            ),
            stageObjectives = listOf(
                "Clear breached entry airlock guards.",
                "Hold the upper observation deck.",
                "Eliminate escaped splicing targets.",
                "Survive bridge breach alarms.",
                "Defeat The Abomination in Cell C.",
                "Secure the classified server vault.",
                "Defend the glowing stasis corridor.",
                "Eliminate reactor ring stabilizers.",
                "Endure the bio-hazard lockout waves.",
                "Defeat Nemesis Prototype in Arena B.",
                "Clear Sub-Level 9 security.",
                "Hold the archive download terminal.",
                "Eliminate bio-turbine protectors.",
                "Survive unstable rift discharges.",
                "Defeat The Nemesis Prime."
            )
        ),

        // CHAPTER 7 — DESERT_FRONTIER
        ChapterNarrative(
            title = "THE LOST FRONTIER",
            environmentSummary = "Windswept canyon badlands, abandoned desert mines, wrecked armored convoys, rock arches, and ancient trench lines.",
            theaterBrief = "The rift spilled across the forbidden badlands. Cross the canyon gauntlet to reach the mountain relay gate.",
            storyArc = "Far beyond the dead zones lies a shattered frontier where fleeing military convoys fought and vanished beneath alien shock waves.",
            endingTransmission = "Frontier gate unsealed. Massive atmospheric storms gather above the fortified mountain citadel ahead.",
            nextChapterHint = "NEXT: THE LAST SIGNAL",
            bossNames = listOf("Burrower", "The Warlord", "The Gatekeeper"),
            bossEncounterBriefs = listOf(
                "Subterranean canyon terror erupting beneath drifting sandstorms.",
                "Armored raider champion commanding scavenged frontier heavy gear.",
                "Monolithic alien sentinel barring the mountain ascent pass."
            ),
            stageNames = listOf(
                "Red Rock Entry", "Wrecked Convoy", "Mine Shaft Six", "Dry Gorge", "Tremor Flat",
                "Rusty Derrick", "Bandit Trench", "Sunken Bridge", "Salt Ridge", "Raider Citadel",
                "Boneyard Road", "Canyon Bottleneck", "Dust Storm Alley", "Fossil Basin", "Gate of Stone"
            ),
            locations = listOf(
                "Badlands Border", "Destroyed Armor Column", "Abandoned Copper Mine", "Rattlesnake Arroyo", "Shifting Dune Basin",
                "Old Oil Field", "Frontier Outpost West", "Collapsed Span", "Sun-Bleached Crest", "Scrap Fortification",
                "Lost Tank Crossing", "Twin Mesa Narrows", "Wind-Scoured Gulch", "Ancient Seabed", "Mountain Ascent Arch"
            ),
            stageBriefings = listOf(
                "Cross the crimson frontier where abandoned armor rusts in deep sand.",
                "Hold the wrecked convoy line against sweeping desert flankers.",
                "Eliminate subterranean scouts crawling from abandoned Mine Shaft Six.",
                "Survive ambush crossfire inside the narrow red-rock gorge.",
                "Brace for seismic eruptions and destroy the giant Burrower.",
                "Clear the oil field derricks turned into improvised alien beacons.",
                "Hold old trench lines dug by the last fleeing garrison battalion.",
                "Eliminate heavy scouts perched along the collapsed canyon span.",
                "Endure blinding grit waves across the sun-bleached salt ridge.",
                "Break The Warlord's fortified stronghold in the badlands.",
                "Push past burned tank husks lining the dead boneyard road.",
                "Hold the twin mesa narrows while reinforcements funnel directly in.",
                "Eliminate forward spotters calling artillery through the dust storm.",
                "Survive wide-open assaults across the exposed fossil basin.",
                "Vanquish The Gatekeeper blocking the ascent toward the peak."
            ),
            stageObjectives = listOf(
                "Clear frontier border patrols.",
                "Hold the wrecked convoy cover line.",
                "Eliminate mine shaft scout leaders.",
                "Survive canyon ambush volleys.",
                "Defeat Burrower on Tremor Flat.",
                "Sweep derrick beacon operators.",
                "Defend the abandoned frontier trench.",
                "Eliminate span snipers and captains.",
                "Endure dust waves on Salt Ridge.",
                "Defeat The Warlord at the citadel.",
                "Clear the boneyard tank column.",
                "Hold the twin mesa chokepoint.",
                "Eliminate dust-storm spotters.",
                "Survive fossil basin encirclement.",
                "Defeat The Gatekeeper at the arch."
            )
        ),

        // CHAPTER 8 — MOUNTAIN_FORTRESS
        ChapterNarrative(
            title = "THE LAST SIGNAL",
            environmentSummary = "High-altitude stone fortress carved into jagged peaks, steel sky-bridges, radar bunkers, and storm-lashed battlements.",
            theaterBrief = "One allied mountain citadel still answers the call. Climb through the storm and ignite the counter-signal.",
            storyArc = "Humanity's final listening fortress clings to a frozen summit above the clouds—under siege by forces trying to silence Earth's last warning beacon.",
            endingTransmission = "The Last Signal broke through the alien static—and locked onto a floating biome citadel hovering just beyond the upper atmosphere.",
            nextChapterHint = "NEXT: THE ALIEN DOMINION",
            bossNames = listOf("Storm Bringer", "The Signal Keeper", "The Ascendant"),
            bossEncounterBriefs = listOf(
                "Crackling high-altitude warform harnessing lightning strikes.",
                "Grand frequency warden jamming Earth's final orbital relay.",
                "Winged apex commander hovering above the highest fortress spire."
            ),
            stageNames = listOf(
                "Switchback Ascent", "Cable Car Wreck", "East Battlement", "Radar Bastion", "Thunder Terrace",
                "Armory Vault", "Cloud Bridge", "Sniper Perch", "Mortar Terrace", "Beacon Tower",
                "Wall of Iron", "Lightning Rod", "Summit Courtyard", "Antenna Deck", "The Spire Crest"
            ),
            locations = listOf(
                "Lower Alpine Road", "Broken Gondola Station", "Outer Fortress Wall", "Dish Array One", "Stormfront Ledge",
                "Sub-Peak Bunker", "Span Above Clouds", "West Watch Alcove", "Battery Deck B", "High Relay Tower",
                "North Citadel Gate", "Surge Pylon Field", "Citadel Parade Ground", "Orbital Uplink Pad", "Peak Command Spire"
            ),
            stageBriefings = listOf(
                "Climb the winding alpine approach swept by wind and hostile fire.",
                "Hold the dangling cable-car station against rushing summit raiders.",
                "Eliminate siege spotters breaching the outer stone battlement.",
                "Survive intense barrage beneath the spinning radar dish array.",
                "Strike down Storm Bringer calling lightning over Thunder Terrace.",
                "Clear heavy commandos attempting to loot the sub-peak armory.",
                "Defend the exposed sky-bridge suspended far above the cloud sea.",
                "Eliminate ridge sharpshooters locking down the upper stairways.",
                "Endure relentless mortar rain across the fortified battery terrace.",
                "Defeat The Signal Keeper jamming Earth's last beacon tower.",
                "Breach the reinforced iron gate sealing the inner mountain keep.",
                "Hold the surge pylon field as charged storms ignite the stone.",
                "Eliminate elite shock captains defending the summit courtyard.",
                "Survive countdown waves while the orbital uplink charges to full.",
                "Defeat The Ascendant atop the spire and broadcast the Last Signal."
            ),
            stageObjectives = listOf(
                "Clear the winding switchback approach.",
                "Hold the cable-car station ledge.",
                "Eliminate battlement breach captains.",
                "Survive radar bastion bombardment.",
                "Defeat Storm Bringer on the terrace.",
                "Secure the sub-peak armory vault.",
                "Defend the cloud-bridge crossing.",
                "Eliminate ridge sniper leaders.",
                "Endure mortar rain on the battery deck.",
                "Defeat The Signal Keeper in the tower.",
                "Clear the north iron gate.",
                "Hold the lightning pylon courtyard.",
                "Eliminate summit courtyard captains.",
                "Survive uplink transmission sequence.",
                "Defeat The Ascendant on the spire."
            )
        ),

        // CHAPTER 9 — ALIEN_DOMINION
        ChapterNarrative(
            title = "THE ALIEN DOMINION",
            environmentSummary = "Otherworldly landscape of obsidian monoliths, glowing cyan neural bridges, energy pillars, and transformed floating stone.",
            theaterBrief = "Cross into enemy-remade territory. Shatter the monolith relays and break the Overlord's command guard.",
            storyArc = "Reality bends around the alien bastion—soil replaced by geometric obsidian and pulsing neural veins linking directly upward to the mothership.",
            endingTransmission = "Dominion anchor fractured. The ascension beam is locked wide open directly into the heart of the orbiting mothership.",
            nextChapterHint = "NEXT: THE FINAL RECKONING",
            bossNames = listOf("Ancient Guardian", "The Overlord's General", "The Overlord"),
            bossEncounterBriefs = listOf(
                "Primeval crystalline colossus awakening inside the outer sanctum.",
                "Ruthless alien tactician directing synchronized dominion strikes.",
                "Ruler of the invasion vanguard commanding Earth's transformed realm."
            ),
            stageNames = listOf(
                "Obsidian Threshold", "Neural Crossing", "Monolith Field", "Fractured Plaza", "Sanctum Gate",
                "Echo Hall", "Pulse Conduit", "Crystal Bastion", "Void Promenade", "General's Dais",
                "Gravity Rift", "Starlight Bridge", "Crown Approach", "Sovereign Ring", "Dominion Throne"
            ),
            locations = listOf(
                "Converted Border Zone", "Glowing Spine Span", "Pillar Garden Alpha", "Broken Geometry Deck", "First Ritual Arch",
                "Resonance Corridor", "Energy Vein Trench", "Outer Shard Keep", "Floating Causeway", "Warlord Command Court",
                "Warped Stone Basin", "Upper Tether Walkway", "Royal Spire Steps", "Inner Seal Arena", "Throne of Dominion"
            ),
            stageBriefings = listOf(
                "Step onto obsidian glass pulsing with rhythms from another galaxy.",
                "Hold the glowing neural bridge linking two suspended monolith plateaus.",
                "Eliminate shard wardens energizing the obsidian pillar garden.",
                "Survive geometric energy surges cracking the plaza floor.",
                "Destroy the Ancient Guardian sealing the outer sanctum arch.",
                "Clear echoing corridors patrolled by disciplined dominion sentinels.",
                "Defend the trench housing the main power vein feeding the throne.",
                "Eliminate crystal-armored elites stationed along the shard keep.",
                "Endure relentless airborne fire across the floating void promenade.",
                "Confront The Overlord's General on his elevated command dais.",
                "Fight across warped stone under fluctuating energy bursts.",
                "Hold the starlight tether bridge before enemy squads sever your path.",
                "Eliminate royal honor guards defending the crown spire stairs.",
                "Survive synchronized assault rings inside the sovereign seal.",
                "Defeat The Overlord and seize the ascension beam to orbit."
            ),
            stageObjectives = listOf(
                "Clear the obsidian threshold.",
                "Hold the glowing neural bridge.",
                "Eliminate monolith field wardens.",
                "Survive fractured plaza surges.",
                "Defeat Ancient Guardian at the gate.",
                "Sweep the resonance echo hall.",
                "Defend the energy vein conduit.",
                "Eliminate crystal bastion elites.",
                "Endure void promenade assaults.",
                "Defeat The Overlord's General.",
                "Clear the gravity rift basin.",
                "Hold the starlight tether span.",
                "Eliminate crown spire guards.",
                "Survive sovereign ring barrages.",
                "Defeat The Overlord on the throne."
            )
        ),

        // CHAPTER 10 — ALIEN_MOTHERSHIP
        ChapterNarrative(
            title = "THE FINAL RECKONING",
            environmentSummary = "Interior of the colossal alien mothership with biomechanical walls, glowing plasma veins, nexus cores, and gravity walkways.",
            theaterBrief = "Humanity's final stand unfolds inside the living vessel. Reach the central nexus and end the invasion forever.",
            storyArc = "Every artery, every boss, every shard led here. Deep inside the mothership waits the Primordial intelligence pulling the strings of the network.",
            endingTransmission = "Alien network severed. The mothership collapses into orbit... yet seconds later, a faint encrypted pulse answers from far beyond the solar system.",
            nextChapterHint = "CAMPAIGN COMPLETE — UNKNOWN SIGNAL DETECTED",
            bossNames = listOf("The Eternal Guardian", "The Devourer", "The Primordial"),
            bossEncounterBriefs = listOf(
                "Immortal biomechanical shield-bearer stationed at the core gate.",
                "Ravenous armored horror consuming energy inside the plasma gut.",
                "The true sovereign intelligence behind Project Nemesis and the invasion."
            ),
            stageNames = listOf(
                "Docking Membrane", "Bio-Steel Corridor", "Gravity Spine", "Plasma Artery", "Eternal Gate",
                "Chamber of Echoes", "Neural Furnace", "Harvest Vault", "Ribcage Span", "Maw of the Ship",
                "Memory Matrix", "Core Descent", "Zero-Horizon", "Singularity Ring", "The Primordial"
            ),
            locations = listOf(
                "Hull Breach Entry", "Outer Rib Passage", "Central Spine Lift", "Glowing Bloodway", "Core Barrier Deck",
                "Listening Organ Bay", "Thermal Core Duct", "Captured Signal Vault", "Upper Hull Arch", "Digestive Plasma Pit",
                "Alien Archive Heart", "Sub-Core Walkway", "Observation Abyss", "Final Conduit Halo", "Central Nexus Core"
            ),
            stageBriefings = listOf(
                "Breach the pulsing hull membrane where human weapons hiss against alien bone.",
                "Hold the ribbed bio-steel corridor as vessel antibodies swarm forward.",
                "Eliminate synaptic drones orchestrating defense along the central spine.",
                "Survive surging plasma waves flashing along the glowing vessel artery.",
                "Shatter The Eternal Guardian blocking entry to the inner vessel.",
                "Clear biomechanical echoes mimicking fallen human radio calls.",
                "Defend the neural furnace deck against scorching shockwave assaults.",
                "Eliminate archive keepers harvesting Earth's memories inside the vault.",
                "Endure gravity ripples across the high ribcage overpass.",
                "Slay The Devourer dominating the churning plasma pit.",
                "Push through the memory matrix revealing civilizations erased before us.",
                "Hold the steep sub-core walkway as the vessel begins destabilizing.",
                "Eliminate final nexus protectors guarding the abyss overlook.",
                "Survive the vessel's desperate all-out defense inside the singularity ring.",
                "Confront The Primordial and sever the alien biological network forever."
            ),
            stageObjectives = listOf(
                "Clear defenders at the docking membrane.",
                "Hold the bio-steel breach corridor.",
                "Eliminate spine synaptic controllers.",
                "Survive plasma artery surges.",
                "Defeat The Eternal Guardian.",
                "Sweep the chamber of echoes.",
                "Defend the neural furnace deck.",
                "Eliminate harvest vault keepers.",
                "Endure ribcage bridge firestorms.",
                "Defeat The Devourer in the pit.",
                "Clear the memory matrix guards.",
                "Hold the destabilizing core descent.",
                "Eliminate zero-horizon captains.",
                "Survive the singularity ring siege.",
                "Defeat The Primordial and end the war."
            )
        )
    )
}

package energy.lux.uiservices.catalog;

import energy.lux.inputs.ElectricitySliderIds;

import java.util.*;

/**
 * G3-U4 — the model's help texts, VERBATIM from the UI-remake's {@code Classes/Class.J_InfoText.java}
 * (branch {@code main_UI-remake}). In AnyLogic every slider carries an info icon whose OnClick calls
 * {@code zero_Interface.f_setInfoText(v_infoText.<key>, ...)}; headless there is no info screen, so the texts
 * travel as DATA through {@code GET /catalog} and the frontend renders them.
 *
 * <p><b>Generated, not retyped</b>: the map below was extracted mechanically from the source file, so the
 * Dutch is byte-identical to the team's (including its typos — "hoveelheid", "geisoleerd", "laadstrategieën").
 * Do not "fix" them here; they are the team's copy.
 *
 * <p><b>Not carried over</b>:
 * <ul>
 *   <li>{@code lorumIpsum} — placeholder text.</li>
 *   <li>{@code scenario1..scenario6} — the 6 NEW dynamic slots the remake added
 *       ({@code REMAKE_DELTA - interface} §8). They are empty in the class and filled at runtime by
 *       {@code Zero_Interface.f_initializeScenarioInformation} from {@code t_scenario_current}/{@code _future}/
 *       {@code _custom}. Their filler lives in the scenario machinery, not here.</li>
 *   <li>{@code restrictWidth(txt, width_ch)} — a hard-wrapping helper for AnyLogic's fixed-width text shapes.
 *       That is CSS in the web UI; STRIPPED and declared, per the UI-tail convention.</li>
 *   <li>The class also DROPPED {@code implements Serializable} + {@code serialVersionUID} in the remake, which
 *       breaks old model snapshots. Irrelevant here: lux2 never serialized it.</li>
 * </ul>
 *
 * <p>Moves to the middle layer when Erik's design lands (Track K, standing G3 constraint).
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class InfoTexts {

    private InfoTexts() {}

    /** key -> Dutch help text, in source declaration order. */
    private static final Map<String, String> TEXTS = new LinkedHashMap<>();

    static {
        TEXTS.put("publicVersionWarning", "In de publieke variant zijn een aantal functionaliteiten uitgezet en zijn bepaalde bedrijven en hun data afgeschermd.");
        TEXTS.put("electricityDemandReduction", "Met deze slider kun je het basisverbruik van stroom voor huizen en bedrijven aanpassen. Een positief percentage betekent dat ze minder verbruiken dan in het basis scenario. Een negatief percentage betekent dat het verbruik is toegenomen. Dit past niet de hoeveelheid stroombehoefte aan voor specifieke apparaten die apart in het model zitten zoals warmtepompen en elektrische auto's. Zie hiervoor de besparingsslider in de tabjes warmte of transport.");
        TEXTS.put("householdElectricityDemandReduction", "Met deze slider kun je het basisverbruik van stroom voor huizen aanpassen. Een positief percentage betekent dat ze minder verbruiken dan in het basis scenario. Een negatief percentage betekent dat het verbruik is toegenomen. Dit past niet de hoeveelheid stroombehoefte aan voor specifieke apparaten die apart in het model zitten zoals warmtepompen en elektrische auto's. Zie hiervoor de besparingsslider in de tabjes warmte of transport.");
        TEXTS.put("companyElectricityDemandReduction", "Met deze slider kun je het basisverbruik van stroom voor bedrijven aanpassen. Een positief percentage betekent dat ze minder verbruiken dan in het basis scenario. Een negatief percentage betekent dat het verbruik is toegenomen. Dit past niet de hoeveelheid stroombehoefte aan voor specifieke apparaten die apart in het model zitten zoals warmtepompen en elektrische auto's. Zie hiervoor de besparingsslider in de tabjes warmte of transport.");
        TEXTS.put("householdRooftopPV", "Met deze slider kun je instellen welk aandeel van de huizen zonnepanelen op hun dak heeft liggen. De aanname wordt gemaakt dat voor ieder huis de helft van het dakoppervlak belegd kan worden met PV panelen van gemiddeld 200Wp per m2. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("companyRooftopPV", "Met deze slider kun je instellen welk deel van alle daken van de bedrijven zonnepanelen bevat. Het aantal zonnepanelen voor een bedrijf wordt geschaald naar het dak oppervlak van het bedrijf. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("landPV", "Met deze slider kun je instellen hoeveel zonneparken er in het model zitten. 1 hectare zonnepark heeft een piek opwek van 1 MW. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("landWind", "Met deze slider kun je instellen hoeveel windmolens er in het model zitten. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("householdBatteries", "Met deze slider kun je instellen welk aandeel van de huizen die zonnepanelen op hun dak hebben liggen een batterij hebben. De thuisbatterijen sturen op zoveel mogelijk zelfconsumptie van zonne-energie. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("householdElectricCooking", "Met deze slider kun je instellen welk aandeel van de huizen elektrisch koken.");
        TEXTS.put("householdElectricityConsumptionGrowth", "Met deze slider kun je het basisverbruik van stroom voor huizen aanpassen. Een positief percentage betekent dat ze meer verbruiken dan in het basis scenario. Een negatief percentage betekent dat het verbruik is afgenomen. Dit past niet de hoeveelheid stroombehoefte aan voor specifieke apparaten die apart in het model zitten zoals warmtepompen en elektrische auto's. Zie hiervoor de besparingsslider in de tabjes warmte of transport.");
        TEXTS.put("curtailment", "Met deze knop kun je curtailment van stroom productie door huizen en bedrijven aan of uit zetten. Zet je hem aan, dan wordt alle energie productie die niet in de gecontracteerde teruglevercapaciteit past gecurtailt (oftewel: 'weggegooit')");
        TEXTS.put("gridBattery_default", "Met deze slider kun je instellen hoe groot de buurtbatterij is. Deze batterij probeert het profiel van het gehele model vlak te trekken.");
        TEXTS.put("gridBattery_residential", "Met deze slider kun je instellen hoe groot de buurtbatterijen zijn. Stel je hem bijvoorbeeld in op 1 MWh, dan heeft elke trafo in het model een buurtbatterij van 1 MWh. Deze batterijen proberen vervolgens het profiel van hun eigen trafo vlak te trekken.");
        TEXTS.put("heatDemandReduction", "Met deze slider kun je de behoefte aan warmte voor huizen en bedrijven aanpassen. Een positief percentage betekent dat ze minder warmte nodig hebben dan in het basis scenario. Een negatief percentage betekent dat ze meer warmte nodig hebben. Dit verandert niet de temperatuur in het gebouw, maar de benodigde hoeveelheid energie om te verwarmen. Deze slider gaat bijvoorbeeld over betere isolatie in de gebouwen.");
        TEXTS.put("gasBoiler", "Met deze slider kun je instellen welk aandeel van de huizen en bedrijven verwarmen met een gasboiler. Dit heeft betrekking op het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("electricHeatpump", "Met deze slider kun je instellen welk aandeel van de huizen en bedrijven verwarmen met een elektrische warmtepomp. Dit heeft betrekking op het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("hybridHeatpump", "Met deze slider kun je instellen welk aandeel van de huizen en bedrijven verwarmen met een hybride warmtepomp. Dit heeft betrekking op het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("heatGrid", "Met deze slider kun je instellen welk aandeel van de huizen en bedrijven verwarmen via een warmtenet. Dit heeft betrekking op het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("electricBoiler", "Met deze slider kun je instellen welk aandeel van de huizen en bedrijven verwarmen met een elektrische boiler. Dit heeft betrekking op het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("householdHeatDemandReduction", "Met deze slider kun je de behoefte aan warmte voor huizen aanpassen. Een positief percentage betekent dat ze minder warmte nodig hebben dan in het basis scenario. Een negatief percentage betekent dat ze meer warmte nodig hebben. Dit verandert niet de temperatuur in het gebouw, maar de benodigde hoeveelheid energie om te verwarmen. Deze slider gaat bijvoorbeeld over betere isolatie in de gebouwen.");
        TEXTS.put("householdGasBoiler", "Met deze slider kun je instellen welk aandeel van de huizen verwarmen met een gasboiler. Dit heeft betrekking op het verwarmen van de ruimtes en de vraag naar warm water. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("householdElectricHeatpump", "Met deze slider kun je instellen welk aandeel van de huizen verwarmen met een elektrische warmtepomp. Dit heeft betrekking op het verwarmen van de ruimtes en de vraag naar warm water. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("householdHybridHeatpump", "Met deze slider kun je instellen welk aandeel van de huizen verwarmen met een hybride warmtepomp. Dit heeft betrekking op het verwarmen van de ruimtes en de vraag naar warm water. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("householdHeatGrid", "Met deze slider kun je instellen welk aandeel van de huizen verwarmen via een warmtenet. Dit heeft betrekking op het verwarmen van de ruimtes en de vraag naar warm water. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("householdElectricBoiler", "Met deze slider kun je instellen welk aandeel van de huizen verwarmen met een elektrische boiler. Dit heeft betrekking op het verwarmen van de ruimtes en de vraag naar warm water. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("householdHTDistrictHeating", "Met deze knop kun je alle huizen aansluiten op een hoog-temperatuur warmtenet. Als er geen warmtebron ingesteld is voor het warmtenet dan wordt de warmte als import gerekend.");
        TEXTS.put("householdLTDistrictHeating", "Met deze knop kun je alle huizen aansluiten op een laag-temperatuur warmtenet. In de huizen wordt een warmtepomp geplaatst om de warmte verder op te waarderen. Als er geen warmtebron ingesteld is voor het warmtenet dan wordt de warmte als import gerekend.");
        TEXTS.put("householdAirconditioning", "Met deze slider kun je instellen welk aandeel van de huizen een air conditioning unit hebben.");
        TEXTS.put("householdAdditionalInsulation", "Met deze slider kun je instellen welk aandeel van de huizen extra geisoleerd zijn. Deze huizen hebben 30% minder warmtebehoefte voor het verwarmen van ruimtes.");
        TEXTS.put("householdRooftopPT", "Met deze slider kun je instellen welk aandeel van de huizen PhotoThermische panelen op hun dak heeft liggen. Maar let op: Als er PT op het dak ligt, is er minder ruimte voor PV panelen, en zal de maximale potentiele opbrengst van PV voor die huizen dus verminderen.");
        TEXTS.put("companyHeatDemandReduction", "Met deze slider kun je de behoefte aan warmte voor bedrijven aanpassen. Een positief percentage betekent dat ze minder warmte nodig hebben dan in het basis scenario. Een negatief percentage betekent dat ze meer warmte nodig hebben. Dit verandert niet de temperatuur in het gebouw, maar de benodigde hoeveelheid energie om te verwarmen. Deze slider gaat bijvoorbeeld over betere isolatie in de gebouwen.");
        TEXTS.put("companyGasBoiler", "Met deze slider kun je instellen welk aandeel van de bedrijven verwarmen met een gasboiler. Dit heeft betrekking op het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("companyElectricHeatpump", "Met deze slider kun je instellen welk aandeel van de bedrijven verwarmen met een elektrische warmtepomp. Dit heeft betrekking op het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("companyHybridHeatpump", "Met deze slider kun je instellen welk aandeel van de bedrijven verwarmen met een hybride warmtepomp. Dit heeft betrekking op het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("companyHeatGrid", "Met deze slider kun je instellen welk aandeel van de bedrijven verwarmen via een warmtenet. Dit heeft betrekking op het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("companyElectricBoiler", "Met deze slider kun je instellen welk aandeel van de bedrijven verwarmen met een elektrische boiler. Dit heeft betrekking op het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("companyCustomHeating", "Deze slider is puur visueel. In deze slider is weergegeven welk aandeel van de bedrijven verwarmen met een Custom warmte systeem. Een Custom systeem betekent hier een systeem dat bestaat uit meerdere verschillende warmte producerende apparaten of andere complexe situaties. Omdat deze systemen zo complex zijn, zijn ze niet simpelweg te vervangen door een enkel ander systeem. Daarom kan je deze slider ook niet aanpassen.");
        TEXTS.put("mobilityDemandReduction", "Met deze slider kun je de hoeveelheid transportbewegingen van wagens aanpassen. Een positief percentage betekent dat ze minder kilometers per jaar rijden dan in het basis scenario. Een negatief percentage betekent dat ze meer kilometers gaan rijden. Deze slider verandert niet het aantal voertuigen.");
        TEXTS.put("chargingBehaviour", "Hier kun je verschillende laadstrategieën selecteren. Standaard wordt er dom geladen, dat wil zeggen dat de wagen op moment van aankomst inprikt en op vol vermogen laad tot de batterij vol is. Bij Max Spread kijkt de wagen op moment van aankomst wanneer hij weer moet vertrekken en verdeelt hij zijn laadbehoefte gelijk over deze tijd. Bij Max Power probeert hij te laden op het maximale vermogen wat nog binnen de aansluiting past, echter als de accu daardoor niet vol zou zijn voordat de wagen vertrekt wordt aan het einde alsnog op vol vermogen geladen. Hierdoor kan de aansluitingscapaciteit alsnog worden overschreden.");
        TEXTS.put("mobilitySmartCharging", "Standaard laden autos gewoon met een standaard vermogen. Vink je deze knop aan, dan gaan de autos slim laden: Voertuigen laden op met een zo vlak mogelijk profiel, waardoor ze vervolgens wel hun geplande rit kunnen maken, zonder voor grote pieken te zorgen.");
        TEXTS.put("electricTrucks", "Met deze slider kun je instellen welk aandeel van alle vrachtwagens elektrisch is. Als je deze slider verhoogt dan wordt eerst geprobeerd vrachtwagens die rijden op fossiele brandstof te vervangen door elektrische vrachtwagens. Eventueel daarna worden vrachtwagens die rijden op waterstof omgezet in elektrische vrachtwagens. Als je deze slider verlaagt dan worden elektrische vrachtwagens omgezet naar vrachtwagens die rijden op fossiele brandstof. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("hydrogenTrucks", "Met deze slider kun je instellen welk aandeel van alle vrachtwagens op waterstof rijdt. Als je deze slider verhoogt dan wordt eerst geprobeerd vrachtwagens die rijden op fossiele brandstof te vervangen door vrachtwagens die rijden op waterstof. Eventueel daarna worden elektrische vrachtwagens omgezet in vrachtwagens die rijden op waterstof. Als je deze slider verlaagt dan worden vrachtwagens die rijden op waterstof omgezet naar vrachtwagens die rijden op fossiele brandstof. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("fossilTrucks", "Met deze slider kun je instellen welk aandeel van alle vrachtwagens op fossiele brandstof rijdt. Als je deze slider verhoogt dan wordt eerst geprobeerd elektrische vrachtwagens te vervangen door vrachtwagens die rijden op fossiele brandstof. Eventueel daarna worden vrachtwagens die rijden op waterstof omgezet in vrachtwagens die rijden op fossiele brandstof. Als je deze slider verlaagt dan worden vrachtwagens die rijden op fossiele brandstof omgezet naar elektrische vrachtwagens. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("electricVans", "Met deze slider kun je instellen welk aandeel van alle busjes elektrisch is. Als je deze slider verhoogt dan worden busjes die rijden op fossiele brandstof vervangen door elektrische busjes. Als je deze slider verlaagt dan worden elektrische busjes omgezet naar busjes die rijden op fossiele brandstof. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("fossilVans", "Met deze slider kun je instellen welk aandeel van alle busjes op fossiele brandstof rijdt. Als je deze slider verhoogt dan worden elektrische busjes vervangen door busjes die rijden op fossiele brandstof. Als je deze slider verlaagt dan worden busjes die rijden op fossiele brandstof omgezet naar elektrische busjes. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("electricCars", "Met deze slider kun je instellen welk aandeel van alle auto's elektrisch is. Als je deze slider verhoogt dan worden auto's die rijden op fossiele brandstof vervangen door elektrische auto's. Als je deze slider verlaagt dan worden elektrische auto's omgezet naar auto's die rijden op fossiele brandstof. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("fossilCars", "Met deze slider kun je instellen welk aandeel van alle auto's op fossiele brandstof rijdt. Als je deze slider verhoogt dan worden elektrische auto's vervangen door auto's die rijden op fossiele brandstof. Als je deze slider verlaagt dan worden auto's die rijden op fossiele brandstof omgezet naar elektrische auto's. De minimum waarde van de slider is gezet op de hoveelheid die al in het huidige scenario aanwezig is.");
        TEXTS.put("householdPublicChargersBehaviour", "Met deze knoppen kun je instellen wat het laadgedrag is van de publieke laadpalen. Met V1G wordt uitgesteld laden of 'slim' laden bedoeld. Met V2G kunnen de voertuigen ook terugleveren aan het net.");
        TEXTS.put("householdPublicParkingV1G", "Met deze slider kun je instellen welk aandeel van de publieke laadpalen V1G ondersteunen.");
        TEXTS.put("householdPublicParkingV2G", "Met deze slider kun je instellen welk aandeel van de publieke laadpalen V2G ondersteunen.");
        TEXTS.put("householdPrivateParking", "Met deze slider kun je instellen welk aandeel huizen met een eigen oprit een EV heeft.");
        TEXTS.put("householdPublicParking", "Met deze slider kun je instellen hoe veel publieke laadpalen er in het model zitten. Door meer publieke laadpalen toe te voegen verdwijnen er auto's die op fossiele brandstoffen rijden.");
        TEXTS.put("EVsThatSupportV2G", "Met deze slider kun je instellen welk aandeel van EVs de mogelijkheid hebben om te ontladen (V2G)");
        TEXTS.put("activateV2GPrivatePublicChargers", "Met deze knop kun je V2G activeren voor publieke laadpalen. Hierbij zullen alle laadpalen die het ondersteunen V2G toepassen wanneer het volgens de geselecteerde laadstrategie gewenst is.");
        TEXTS.put("activateV2GPrivateParkedCars", "Met deze knop kun je V2G activeren voor privé geparkeerde EVs . Hierbij zullen alle EVs die het ondersteunen V2G toepassen wanneer het volgens de geselecteerde laadstrategie gewenst is.");
        TEXTS.put("chargingStrategyPublicChargers", "Met dit drop down menu kun je uitkiezen welke laad strategie je wilt toepassen op alle actieve publieke laadpalen.");
        TEXTS.put("chargingAttitudePrivateParkedCars", "Met dit drop down menu kun je uitkiezen welke laad strategie je wilt toepassen op alle prive geladen EVs");
        TEXTS.put("i_mapOverlayLegend_congestion_Degrees", "Als een GIS-object (zoals een pand of transformator) groen wordt weergegeven, is er nog voldoende beschikbare capaciteit. Een oranje object duidt erop dat tijdens de jaarsimulatie de grens van 70% van de capaciteit (voor panden: de contractcapaciteit) is overschreden. Een rood object betekent dat de volledige capaciteit (100%) is overschreden.");
        TEXTS.put("i_mapOverlayLegend_congestion_Types", "Met deze knoppen kun je selecteren welk type belasting je wilt visualiseren: Afname, teruglevering, of de maximum belasting van beide.");
    }

    /**
     * The slider-id -> info-key wiring, taken from the remake tab XMLs: every {@code i_*} info image's
     * OnClickCode names its {@code v_infoText.<key>}. Extracted mechanically from
     * {@code tab{Electricity,Heating,Mobility}/Levels/Level.level.xml}; tabEHub has no info icons.
     *
     * <p>TWO SOURCE SLIPS, marked rather than copied:
     * <ul>
     *   <li>{@code i_heatingGasBrander} points at {@code householdRooftopPV} — the solar-panel text under the
     *       gas-boiler slider. GERECONSTRUEERD to {@code householdGasBoiler}, which is the field that exists and
     *       says what the slider does.</li>
     *   <li>{@code i_householdLTDistrictHeating} points at {@code householdElectricHeatpump} while
     *       {@code householdLTDistrictHeating} exists. Moot here — lux2 has no LT-district-heating slider —
     *       recorded so it is not lost.</li>
     * </ul>
     */
    private static final Map<String, String> BY_SLIDER = new LinkedHashMap<>();

    static {
        // tabElectricity
        BY_SLIDER.put(ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT, "householdRooftopPV");
        BY_SLIDER.put(ElectricitySliderIds.HOUSEHOLD_BATTERIES_PCT, "householdBatteries");
        BY_SLIDER.put(ElectricitySliderIds.HOUSEHOLD_ELECTRIC_COOKING_PCT, "householdElectricCooking");
        BY_SLIDER.put(ElectricitySliderIds.HOUSEHOLD_CURTAILMENT, "curtailment");
        BY_SLIDER.put(ElectricitySliderIds.HOUSEHOLD_DEMAND_INCREASE_PCT, "householdElectricityConsumptionGrowth");
        BY_SLIDER.put(ElectricitySliderIds.COMPANY_ROOFTOP_PV_PCT, "companyRooftopPV");
        BY_SLIDER.put(ElectricitySliderIds.COMPANY_DEMAND_REDUCTION_PCT, "electricityDemandReduction");
        BY_SLIDER.put(ElectricitySliderIds.COMPANY_CURTAILMENT, "curtailment");
        BY_SLIDER.put(ElectricitySliderIds.LARGE_SCALE_PV_HA, "landPV");
        BY_SLIDER.put(ElectricitySliderIds.LARGE_SCALE_WIND_MW, "landWind");
        BY_SLIDER.put(ElectricitySliderIds.GRID_CURTAILMENT, "curtailment");
        // ElectricitySliderIds.GRID_BATTERIES_MWH is project-dependent: see infoKey(String, boolean).
        // tabHeating
        BY_SLIDER.put("household_heat_pump_pct", "householdElectricHeatpump");
        BY_SLIDER.put("household_gas_burner_pct", "householdGasBoiler"); // GERECONSTRUEERD, see above
        BY_SLIDER.put("household_hybrid_heatpump_pct", "householdHybridHeatpump");
        BY_SLIDER.put("household_insulation_pct", "householdAdditionalInsulation");
        BY_SLIDER.put("household_airco_pct", "householdAirconditioning");
        BY_SLIDER.put("household_rooftop_pt_pct", "householdRooftopPT");
        BY_SLIDER.put("company_heat_demand_reduction_pct", "companyHeatDemandReduction");
        // tabMobility
        BY_SLIDER.put("household_private_ev_pct", "householdPrivateParking");
        BY_SLIDER.put("household_private_charging_strategy", "chargingAttitudePrivateParkedCars");
        BY_SLIDER.put("household_evs_v2g_pct", "EVsThatSupportV2G");
        BY_SLIDER.put("household_v2g_private_active", "activateV2GPrivateParkedCars");
        BY_SLIDER.put("household_public_chargers_pct", "householdPublicParking");
        BY_SLIDER.put("household_public_charging_strategy", "chargingStrategyPublicChargers");
        BY_SLIDER.put("household_chargers_v1g_pct", "householdPublicParkingV1G");
        BY_SLIDER.put("household_chargers_v2g_pct", "householdPublicParkingV2G");
        BY_SLIDER.put("household_v2g_chargers_active", "activateV2GPrivatePublicChargers");
        BY_SLIDER.put("company_mobility_demand_reduction_pct", "mobilityDemandReduction");
    }

    /** All help texts, key -> Dutch, in source order. Served whole so the frontend can key on anything. */
    public static Map<String, String> all() {
        return new LinkedHashMap<>(TEXTS);
    }

    /**
     * The info key for a catalog slider, or {@code null} when the source has no info icon for it.
     * {@code grid_batteries_mwh} is the one project-dependent case: the electricity tab's icon names
     * {@code gridBattery_residential} ("elke trafo krijgt een buurtbatterij"), which is only true for a
     * residential project; the class also carries {@code gridBattery_default} for the single-battery case.
     */
    public static String infoKey(String sliderId, boolean residential) {
        if (ElectricitySliderIds.GRID_BATTERIES_MWH.equals(sliderId)) {
            return residential ? "gridBattery_residential" : "gridBattery_default";
        }
        return BY_SLIDER.get(sliderId);
    }
}

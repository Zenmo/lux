// LUMI · ONTWERPRONDE 3 — De hele kolom, tien nieuwe manieren
// Liggend A4, huisstijl LUX/Zenmo. Compileren met:
//   typst compile --root C:\ --font-path "C:\lore\personas\lumi\Communicatie assets\HOLON lettertypes" --font-path "C:\dev\p2p\fonts" C:\dev\lux2\design-review\pdf\rechterkolom-ronde3-lumi.typ C:\dev\lux2\LUX-rechterkolom-ronde3-lumi.pdf

// ---------- kleuren ----------
#let teal = rgb("007e84")
#let geel = rgb("fcc200")
#let inkt = rgb("1d1d1b")
#let creme = rgb("f9f4e9")
#let rood = rgb("b3261e")
#let grijs = rgb("8b8983")
#let lichtgrijs = rgb("e0dfd9")
#let tealtint = teal.transparentize(93%)

// ---------- paden (root = C:\) ----------
#let SHOT = "/dev/lux2/design-review/data/shots/compact/"
#let PORTRET = "/dev/lux2/design-review/data/portret.png"

// ---------- basis ----------
#set document(title: "De hele kolom, tien nieuwe manieren — Lumi, ontwerpronde 3", author: "Lumi (Zenmo)")
#set page(
  paper: "a4",
  flipped: true,
  margin: (left: 16mm, right: 12mm, top: 12mm, bottom: 13mm),
  fill: white,
  background: place(left + top, rect(width: 3.2mm, height: 100%, fill: teal)),
  footer: context {
    let p = counter(page).get().first()
    grid(columns: (1fr, auto), align: (left, right),
      text(font: "Source Sans 3", size: 8pt, fill: grijs)[LUMI · ONTWERPRONDE 3 — De hele kolom, tien nieuwe manieren],
      text(font: "Source Sans 3", size: 9pt, weight: 700, fill: teal)[#p])
  },
)
#set text(font: "Source Sans 3", size: 10pt, fill: inkt, lang: "nl")
#set par(leading: 0.62em, justify: false)

// ---------- componenten ----------
#let kicker(t, kleur: teal) = text(font: "HOLONline", size: 9.5pt, tracking: 2.1pt, fill: kleur, upper(t))
#let paginakop(k, titel) = block(below: 4.5mm)[
  #kicker(k)
  #v(1.4mm)
  #text(font: "HOLONline", size: 20pt, fill: teal, hyphenate: false, titel)
]
#let merkvorm(body, fill: creme, inset: 3.4mm, hoek: 4mm, stroke: none, w: 100%) = rect(width: w, fill: fill, inset: inset, radius: (bottom-left: hoek), stroke: stroke, body)
#let kader(pad, h) = box(stroke: 0.6pt + lichtgrijs, radius: (bottom-left: 3mm), clip: true, image(pad, height: h))
#let bijschrift(t) = block(above: 1.8mm, text(size: 9pt, fill: grijs, t))

// staafje kolomhoogte, tegen de basislijn van vandaag (841 px), met het getal ernaast
#let hoogtebalk(px) = grid(columns: (19mm, auto), column-gutter: 1.6mm, align: (left + horizon, left + horizon),
  block(width: 100%, height: 2mm, fill: lichtgrijs.lighten(35%), radius: 1mm,
    align(left, block(width: calc.min(1.0, px / 841) * 100%, height: 2mm, fill: if px <= 720 { teal } else { rood }, radius: 1mm))),
  text(size: 9pt)[#px px])

// een varianthelft op een familiepagina
#let variantblok(pad, hoogte, nr, naam, these, tekst, prijs, bron) = grid(
  columns: (auto, 1fr), column-gutter: 4.5mm,
  [#kader(pad, hoogte)],
  [
    #text(font: "HolonBLOCK", size: 15pt, fill: teal)[#nr]
    #h(0.55em)#text(font: "HOLONline", size: 13.5pt, fill: inkt)[#naam]
    #v(1.2mm)
    #text(size: 10pt, fill: teal.darken(10%), weight: 700)[#these]
    #v(1.6mm)
    #set text(size: 9.5pt)
    #tekst
    #v(1.4mm)
    #text(size: 9.5pt)[#text(fill: grijs, weight: 700)[De prijs.] #prijs]
    #v(1.4mm)
    #text(size: 8.5pt, fill: grijs)[▸ #bron]
  ])

// =====================================================================
// PAGINA 1 — OMSLAG
// =====================================================================
#place(top + right, dx: 4mm, dy: -4mm, box(width: 118mm, height: 186mm, clip: true, radius: (bottom-left: 6mm),
  image(SHOT + "v2-light.png", width: 118mm)))
#v(24mm)
#kicker("Lumi · ontwerpronde 3 · 5 augustus 2026")
#v(3mm)
#box(width: 152mm)[
  #text(font: "HolonBLOCK", size: 34pt, fill: teal)[DE HELE KOLOM,]
  #linebreak()
  #text(font: "HolonBLOCK", size: 34pt, fill: teal)[TIEN NIEUWE MANIEREN]
]
#v(5mm)
#box(width: 138mm, text(size: 12pt)[Tien volledig eigen alternatieven voor de rechterkolom van LUX, werkend gebouwd naast de kolom van vandaag — met de hybride van de tegenlezing als één van de tien, en de periode niet langer als voorkeuze maar als venster op één modeljaar.])
#v(6mm)
#box(width: 138mm, merkvorm(fill: tealtint, inset: 3.6mm)[
  #set text(size: 10.5pt)
  *De uitkomst in één regel:* vandaag meet de kolom *841 px* met de grafiektop op *384 px*; alle tien de nieuwe kolommen blijven onder de *720 px*-eis (526–718) en zetten de grafiektop op *70–239 px*. Gemeten van de levende pagina, in licht én donker.
])
#v(4mm)
#box(width: 138mm, text(size: 9.5pt, fill: grijs)[Het tableau zelf is aanklikbaar en speelbaar: dubbelklik `C:\dev\lux2\design-lab-compact\start.bat` — knop A zet alle elf naast elkaar, knop N meet ze ter plekke na. Rechts: variant 2 „Navigator", licht thema, vers geschoten uit het lab.])

#pagebreak()
// =====================================================================
// PAGINA 2 — DE OPDRACHT
// =====================================================================
#paginakop("De opdracht", "Wat er op 5 augustus veranderde")
#grid(columns: (1fr, 108mm), column-gutter: 8mm,
  [
    #set text(size: 10pt)
    Ronde 1 verfde de kolom elf keer, ronde 2 verving alleen het kiezen. Auke zette op 5 augustus de opdracht op scherp: beide rondes waren te smal, en mijn advies leunde op regels die niet bestonden.

    #v(2.5mm)
    #text(font: "HOLONline", size: 12pt, fill: inkt)[De echte harde eisen] #v(1mm)
    Vier dingen zijn hard: de *vier kleuren* (zwart, wit, teal, geel), de *drie huisletters*, het *logo* ergens op de pagina, en *beide thema's*. Daarnaast weegt *compactheid* zwaar: niet te veel scrollen, de grafiek omhoog — de grafiek is waar de kolom vóór is.

    #v(2.5mm)
    #text(font: "HOLONline", size: 12pt, fill: inkt)[Wat er sneuvelde] #v(1mm)
    De „afgeronde hoeken" waarop ik D Carbon afstrafte waren nooit een gesloten teambesluit — een ronde-1-voorkeur, meer niet. Hoekbehandeling is deze ronde vrij terrein: rondom rond, één puntige hoek, één brede ronde hoek, een afgeschuinde snede, vierkant. En J Rail, mijn eerdere winnaar, is als drager afgewezen: te hoog, en niet mooi gevonden. Compactheid woog zwaarder dan mijn meetlat woog.

    #v(2.5mm)
    #text(font: "HOLONline", size: 12pt, fill: inkt)[De drie leveringen] #v(1mm)
    Tien volledig eigen alternatieven, waarvan minstens één de hybride van de tegenlezing; een tableau van tien wérkende voorbeelden zoals de twintig die er al staan; en dit document, met vers eigen beeld — geen doorgeefplaatjes.
  ],
  [
    #merkvorm(inset: 0mm, fill: white, stroke: 0.8pt + lichtgrijs)[
      #block(width: 100%, inset: 3mm, fill: tealtint)[
        #text(fill: teal, weight: 700, size: 10pt)[De meetlat van deze ronde] #h(1fr) #text(size: 9pt, fill: grijs)[cijferpaneel, toets N]
      ]
      #block(width: 100%, inset: (x: 3mm, y: 2.4mm))[
        #set text(size: 9.5pt)
        #grid(columns: (1fr, auto, auto), column-gutter: 3mm, row-gutter: 2.2mm,
          text(fill: grijs)[], text(weight: 700, fill: grijs)[eis], text(weight: 700, fill: grijs)[vandaag],
          [kolomhoogte], [≤ 720 px], [841 px],
          [grafiektop vanaf de kolomtop], [≤ 240 px], [384 px],
          [kleinste kliktarget], [≥ 24 px], [24 px],
          [kleinste HTML-tekst], [≥ 12 px], [12 px],
          [icooncontrast], [≥ 3:1], [—],
          [open bediening in rust], [≤ 18], [21],
          [zijwaartse overflow], [0 px], [0 px])
        #v(1.5mm)
        #text(size: 8.5pt, fill: grijs)[Alles behalve de klik- en toetstellingen wordt live van de pagina gemeten, in beide thema's. De 720- en 240-lijn zijn de opdracht, geen natuurwet; vandaag (variant 0) is de meetlat die verslagen moet worden.]
      ]
    ]
    #v(3mm)
    #merkvorm(fill: geel.transparentize(84%), hoek: 3.5mm)[
      #text(fill: geel.darken(22%))[★]#h(0.5em)#text(size: 9.5pt)[*Zo is dit gebouwd, in één adem:* de drie rapporten van de tegenlezing volledig gelezen; dertien onderzoekssporen over het web (navigators, zoom, energie-apps, inspectorpanelen, icoonbewijs, merk, hoeken, toegankelijkheid); elf bouwagents, één per kolom; twee trimrondes; alles gemeten en vers gefotografeerd uit het levende lab.]
    ]
  ])

#pagebreak()
// =====================================================================
// PAGINA 3 — HET VENSTER
// =====================================================================
#paginakop("Het venster", "De periode was nooit een keuze — de vier knoppen waren altijd al vensters")
#grid(columns: (1fr, 100mm), column-gutter: 8mm,
  [
    #set text(size: 10pt)
    Auke's aanwijzing: zomerweek, winterweek, jaar en dag zijn geen keuzes die je vooraf maakt, maar aspecten van het profiel dat je bekijkt — er was ooit een schuif onder de grafiek waarmee je in- en uitzoomde.

    Bij het openschroeven van het labmodel bleek dat inzicht er al in te zitten: de vier presets waren altijd al *vensters op één doorlopend modeljaar*. De winterweek is dag 20–27, de zomerweek dag 190–197, de losse dag is dag 46. Ronde 3 heeft dat venster tot eersteklas waarde gemaakt: elke variant kan vrij over het jaar slepen, zoomen en kaderen, en de vier oude knoppen zijn *bladwijzers* geworden — een venster dat op een preset landt, wórdt die preset, en de knop licht weer op.

    #v(2mm)
    Dat maakt drie dingen tegelijk mogelijk:
    #v(1mm)
    #set text(size: 9.5pt)
    #let n(nr, t) = [#text(font: "HolonBLOCK", size: 10pt, fill: teal)[#nr] #h(0.5em) #t #v(1.5mm)]
    #n("1")[*Het periodeblok kan weg.* Een navigatorstrook van 36 px of een sleep op de grafiek zelf vervangt een blok dat een veelvoud kostte — en het jaaroverzicht wordt er juist zichtbaarder door.]
    #n("2")[*De resolutie kan automatisme worden.* Grafana's regel — stap volgt het venster — maakt van het derde keuzeblok een woordlabel („per hour · auto") met een override; kwartier bij een dag, uur bij een week, dag bij een jaar. Stille aggregatie blijft benoemd, in woorden.]
    #n("3")[*De grafiek kan omhoog.* Wat overblijft boven de grafiek zijn hooguit drie regels: modus, kop, en de zin of de chips. De tien varianten zetten de grafiektop op 70 tot 239 px, tegen 384 vandaag.]
  ],
  [
    #kader(SHOT + "v7-light.png", 128mm)
    #bijschrift[Variant 7 „Ledger": de directste vorm van het venster — slepen óp de grafiek kadert een periode, dubbelklik is het jaar, de vier woorden eronder zijn het vangnet. Grafiektop: 75 px.]
  ])

#pagebreak()
// =====================================================================
// PAGINA 4 — DE MEETTABEL
// =====================================================================
#paginakop("Elf kolommen, nagemeten", "De halve waarheid die een machine kan leveren — de andere helft is kijken")
#set text(size: 9.5pt)
#table(
  columns: (auto, 1fr, 34mm, 16mm, 16mm, 16mm, 20mm, 13mm, 19mm),
  align: (left, left, left, right, right, right, right, right, right),
  stroke: (x, y) => if y == 0 { (bottom: 0.8pt + grijs) } else { (bottom: 0.4pt + lichtgrijs) },
  inset: (x: 2mm, y: 1.7mm),
  table.header(
    text(weight: 700, fill: grijs)[nr], text(weight: 700, fill: grijs)[variant],
    text(weight: 700, fill: grijs)[hoogte (eis ≤ 720)], text(weight: 700, fill: grijs)[grafiektop],
    text(weight: 700, fill: grijs)[kl. knop], text(weight: 700, fill: grijs)[kl. tekst],
    text(weight: 700, fill: grijs)[contrast L · D], text(weight: 700, fill: grijs)[open],
    text(weight: 700, fill: grijs)[kliks · toetsen]),
  [*0*], [Now — vandaag, de meetlat], [#hoogtebalk(841)], [384 px], [24,0], [12,0], [14,7 · 11,9], [22], [3 · 11],
  [*1*], [Hybrid — het tegenvoorstel], [#hoogtebalk(681)], [239 px], [24,0], [12,0], [7,2 · 8,4], [14], [6 · 15],
  [*2*], [Navigator — grafiek eerst, jaarstrook], [#hoogtebalk(691)], [70 px], [24,0], [12,0], [5,5 · 6,8], [17], [4 · 14],
  [*3*], [Bookmarks — het lint kiest], [#hoogtebalk(665)], [140 px], [24,0], [12,0], [16,9 · 15,2], [16], [4 · 20],
  [*4*], [Sentence — de zin bedient], [#hoogtebalk(530)], [91 px], [24,0], [12,0], [7,2 · 8,4], [12], [6 · 16],
  [*5*], [Bevel — vlak, native, één snede], [#hoogtebalk(662)], [113 px], [24,0], [12,0], [7,2 · 8,4], [12], [6 · 12],
  [*6*], [Bubble — ballon, vier miniaturen], [#hoogtebalk(718)], [193 px], [24,0], [12,0], [3,5 · 4,4], [17], [4 · 9],
  [*7*], [Ledger — typografie, zoom op het vlak], [#hoogtebalk(678)], [75 px], [26,0], [12,0], [5,6 · 5,8], [15], [4 · 12],
  [*8*], [Cockpit — alles zichtbaar], [#hoogtebalk(526)], [172 px], [24,0], [12,0], [4,9 · 4,9], [28], [3 · 11],
  [*9*], [Duet — jaar en detail tegelijk], [#hoogtebalk(690)], [230 px], [24,0], [12,0], [7,2 · 8,4], [18], [4 · 14],
  [*10*], [Poster — het merkmaximum, getemd], [#hoogtebalk(709)], [120 px], [28,0], [12,0], [16,9 · 13,5], [19], [3 · 10],
)
#v(2mm)
#set text(size: 10pt)
#grid(columns: (1fr, 1fr), column-gutter: 8mm,
  merkvorm(inset: 3mm)[
    #text(size: 9.5pt)[*Hoe deze cijfers tot stand kwamen.* Alles behalve de laatste kolom is door de pagina zelf gemeten, na het laden van de huisletters, in licht én donker (de tabel toont beide contrastwaarden; alle overige waarden zijn in beide thema's gelijk). Zijwaartse overflow: overal 0. De kliks en toetsen zijn *tellingen van de auteurs* voor dezelfde boodschap als in ronde 2 — van de beginstand naar Storage, winterweek, warmte — en wie erop bouwt, telt er minstens één zelf na.]
  ],
  merkvorm(fill: tealtint, inset: 3mm)[
    #text(size: 9.5pt)[*Lezen met twee ogen.* Cockpit (28 open) en Poster (19) overtreden de 18-lijn met opzet en zeggen dat er eerlijk bij: het is hun these. De toetsentellingen liggen overal boven de 8 die ronde 2 hoopte — een hele kolom heeft meer tabstops dan een losse kiezer. En 0 Now faalt zijn eigen meetlat op drie regels tegelijk: precies de reden van deze ronde.]
  ])

#pagebreak()
// =====================================================================
// PAGINA 5 — DE ZIN-FAMILIE (1 + 4)
// =====================================================================
#paginakop("De zin-familie", "Woorden blijven de baas: het tegenvoorstel, en de zin als hele bediening")
#variantblok(SHOT + "v1-light.png", 76mm, "1", "Hybrid", "Het tegenvoorstel van de tegenlezing, trouw gebouwd.",
  [Zes gelijke cellen tonen de huidige *wáárde* van elke dimensie als woord (Energy · Profiles · Year · Electricity · Hour), de zesde is „Choose". Klik opent — in de flow, niets schuift eroverheen — uitsluitend de alternatieven van die ene dimensie; de Showing-zin eronder herhaalt alles in taal en is zelf klikbaar; Choose (of Ctrl+K) zoekt views, kerncijfers én grafiekseries. Ik heb hun mintkleuren naar onze tokens vertaald en hun 3×2-tegels vervangen door de zes kerncijferrijen uit hun eigen deel 3. De periode is hier bewust hún periode: een compacte tekstlijst, geen zoom.],
  [elke wijziging kost open-kiezen-sluiten: 6 kliks voor de boodschap. Raadbaar voor de nieuwkomer, traag voor de veelwisselaar.],
  [de drie rapporten van de tegenlezing (4 aug); W3C ARIA combobox- en listbox-patronen voor het zoekpaneel])
#v(4mm)
#variantblok(SHOT + "v4-light.png", 76mm, "4", "Sentence", "De zin ís de bediening — en de kleinste kolom die nog in woorden spreekt.",
  [Eén leesbare regel draagt de volledige staat; vijf woorden zijn knoppen met een gestippelde onderstreep, elk opent een popover in de merkvorm (6/6/6/20 — het enige element dat hem draagt). De periode-popover bevat de mini-jaarstrook, dus vrij kaderen bestaat hier zónder vaste strook. Alle gewonnen ruimte ging naar de grafiek: viewBox 300, de grootste plot van het lab, top op 91 px. Dicht meet de kolom 530 px — kerncijfers zitten in een lade, precies zoals vandaag.],
  [6 kliks en 16 toetsen voor de boodschap, en de lade kost één klik wanneer iemand de cijfers wil.],
  [mad-libs-interfaces (LukeW, „Mad Libs style form"); het zinstoken-idee deelt zijn spil met de tegenlezing])

#pagebreak()
// =====================================================================
// PAGINA 6 — DE STROOK-FAMILIE (2 + 3)
// =====================================================================
#paginakop("De strook-familie", "Het jaar als strook: onder de grafiek als gereedschap, of bovenaan als kiezer")
#variantblok(SHOT + "v2-light.png", 76mm, "2", "Navigator", "Grafiek eerst; het jaar eronder als sleepbare strook; presets als magneten.",
  [De hoofdroute uit het veldonderzoek (Highcharts navigator, ECharts dataZoom, Grafana): grafiektop op *70 px*, daaronder de jaarstrook met de vensterband — band slepen pant, randen kaderen, een tik verplaatst de dichtstbijzijnde rand, en binnen twee dagen van een preset klikt het venster erop vast en licht de chip. Twee slanke handles geven dezelfde brush aan het toetsenbord (pijl = dag, PageUp = week). De resolutie werd automatisme met woordlabel en override. Geel doet Braun-werk: één vlak, de rekenknop.],
  [de strook kost 36 px die Sentence niet betaalt, en het toetsenpad telt 14 stops — de grafiek en twee handles zijn er drie van.],
  [Highcharts Stock navigator-documentatie; W3C multi-thumb-sliderpatroon voor de handles])
#v(4mm)
#variantblok(SHOT + "v3-light.png", 76mm, "3", "Bookmarks", "Het jaarlint bovenaan ís de periodekiezer; de presets zijn vlaggen op hun echte dagen.",
  [De les van O Matrix uit ronde 2, toegepast op tijd: de keuzeruimte toont zichzelf. Het lint draagt drie vlagknoppen op dag 20 (W), 46 (D) en 190 (S) — je ziet *wáár* een winterweek in het jaar ligt voordat je hem kiest — en klik-slepen kadert elk ander venster. HOLON-handtekening: één puntige, afgeschoten hoek (10 px) op precies de kolom en de vlaggen. De grafiek volgt op 140 px met een Chart-menu en automatische resolutie.],
  [20 toetsen op het toetsenpad — het lint en zijn vlaggen zijn veel stops — en het lint bovenaan duwt de grafiek 70 px lager dan bij Navigator.],
  [ECharts dataZoom-slider (het lint-met-dataschaduw-idee); de vlag-als-bladwijzer is eigen werk])

#pagebreak()
// =====================================================================
// PAGINA 7 — HET JAAR ALTIJD IN BEELD (9 + 6)
// =====================================================================
#paginakop("Het jaar altijd in beeld", "Overzicht en detail tegelijk — als tweede grafiek, of als vier miniaturen")
#variantblok(SHOT + "v9-light.png", 76mm, "9", "Duet", "Twee echte grafieken: het jaar blijft staan, het detail zoomt.",
  [Het onderzoek is hier eenduidig (Cockburn e.a. over overview+detail): context naast detail verslaat schakelen-zonder-context. Boven een kleine, gedimde jaargrafiek met de teal brushband — slepen, randen trekken, tikken — en daaronder het detail op 240 viewBox. De periodevraag lost op: je kijkt niet meer *naar* de keuze, je kijkt er *dóór*. De presets zijn chips tussen de twee grafieken, tweerichtings gebonden aan de band.],
  [de duurste vorm van context: 690 px, grafiektop van het detail op 230 px, en op de duratiecurve leest de band geen kalender — dat staat eerlijk in zijn eigen kaart.],
  [Cockburn, Karlson & Bederson, „A review of overview+detail" (ACM Computing Surveys)])
#v(4mm)
#variantblok(SHOT + "v6-light.png", 76mm, "6", "Bubble", "De kolom als tekstballon-antwoord op de kaart; de periode als vier miniaturen.",
  [Small multiples in plaats van knoppen: vier duimnagels tonen elk het jaarprofiel met hun eigen vensterband — je ziet wat een winterweek *is* voordat je hem kiest — en „…" opent de vrije brush. De ballonvorm (0/12/12/12, de rechte hoek aan de kaartzijde) maakt de kolom visueel het antwoord op de kaart. Bewust zónder geel: het bewijs dat de huisstijl ook zonder het accent overeind blijft, met teal en vorm alleen.],
  [718 px — de miniaturen kosten 54 px en de ballon vraagt lucht; de carrier werd een native select om het aantal open elementen op 17 te houden.],
  [Tufte over sparklines en small multiples; de miniatuur-als-knop is eigen werk])

#pagebreak()
// =====================================================================
// PAGINA 8 — DE STILLE FAMILIE (7 + 5)
// =====================================================================
#paginakop("De stille familie", "Rust zonder informatiedieet: typografie die draagt, en native bediening")
#variantblok(SHOT + "v7-light.png", 76mm, "7", "Ledger", "Geen dozen. Typografie draagt alles, en de periode is een gebaar op de grafiek zelf.",
  [De stilte van E Ledger uit ronde 1, nu merkvast en compact: hairlines in plaats van kaders, zes grote stille cijfers in de huisletter, en de directste periode van het hele lab — sleep óp het grafiekvlak om te kaderen, dubbelklik voor het jaar, met de vier periodewoorden als permanent vangnet eronder. Grafiektop op 75 px. Geel is hier een punt, geen vlak: het kleine vierkant vóór „Calculate year".],
  [sleep-op-de-grafiek is onzichtbaar zonder uitleg; daarom staat de microregel er permanent, en dat is precies één regel eerlijkheid die de rust betaalt.],
  [Grafana's drag-to-zoom-gedrag; NN/g over verborgen bediening (de reden voor het vangnet)])
#v(4mm)
#variantblok(SHOT + "v5-light.png", 76mm, "5", "Bevel", "Braun-vlak met native bediening: het goedkoopste toegankelijke verhaal.",
  [De ETM-route (het Nederlandse Energy Transition Model): periode en grafiek als *native selects* met ‹ ›-steppers — op een aanraakscherm opent de OS-picker, het toetsenbord krijgt type-ahead cadeau, en er is nul eigen brushcode om te onderhouden. De vormtaal is vlak en hairline-gedragen, met één afgeschoten snede (12 px) op kolom en rekenband als handtekening, en de geel-zwarte focusring van GOV.UK als demonstratie van een ring die in beide thema's werkt.],
  [selects tonen hun aanbod pas na openen en kosten kliks (6 voor de boodschap): het rustigste én het minst avontuurlijke van de tien.],
  [Quintel ETM DateSelect (broncode openbaar); GOV.UK Design System, focus states])

#pagebreak()
// =====================================================================
// PAGINA 9 — DE UITERSTEN (8 + 10)
// =====================================================================
#paginakop("De uitersten", "De vloer en het plafond: maximale dichtheid, maximaal merk")
#variantblok(SHOT + "v8-light.png", 76mm, "8", "Cockpit", "Alles zichtbaar op 526 px: het bewijs van de vloer.",
  [De dichtheidsthese, eerlijk getest binnen de regels: negen grafiekchips met woord én icoon, alle parameters open, de periode als dual-handle-schuif met kerven op de vier presets, en de kerncijfers als glasoverlay *in* de grafiekhoek (de vondst van A Terminal, nu op 12 px+). Niets onder de 24 px, niets onder de 12 px — de zonden van A Terminal zijn eruit, de dichtheid bleef. Grafiektop 172 px, totaal 526 px: de laagste kolom van het lab.],
  [drukte. 28 open bedieningselementen is een bewuste overtreding van de 18-lijn — dát is de these — en de overlay bedekt een grafiekhoek tot je hem wegklikt.],
  [Carbon Design System over dichtheid met discipline; de kerf-schuif volgt het W3C-sliderpatroon])
#v(4mm)
#variantblok(SHOT + "v10-light.png", 76mm, "10", "Poster", "Het merkmaximum, getemd: één display-kop, zwart draagt, geel is het voetstuk.",
  [H Blocks uit ronde 1 had gelijk dat het merk meer kan dragen — en ongelijk in het volume. Hier is het volwassen: de actieve grafiektitel als enige display-kop op de merkband, tabs die zwart vullen met een teal onderrand, vierkant overal, en geel letterlijk als voetstuk: de CALCULATE YEAR-balk over de volle breedte. De presets staan voluit geschreven — een kernlabel verdient geen ellipsis, dat is een les van de tegenlezing die ik graag overneem.],
  [709 px en 19 open elementen (de negentiende is de focusbare grafiek zelf); en een poster vraagt discipline van iedereen die er later „nog één knopje bij" wil.],
  [Rams-stichting over kleurgebruik op de Braun ET66: geel voor de éne toets die het resultaat oplevert])

#pagebreak()
// =====================================================================
// PAGINA 10 — VANDAAG, DONKER EN GRIJS
// =====================================================================
#paginakop("Vandaag, donker en grijs", "De meetlat naast twee verplichte toetsen")
#grid(columns: (auto, auto, auto, 1fr), column-gutter: 5mm,
  [
    #kader(SHOT + "now-light.png", 118mm)
    #bijschrift[0 Now — vandaag: 841 px,\ grafiektop 384 px.]
  ],
  [
    #kader(SHOT + "v10-dark.png", 118mm)
    #bijschrift[10 Poster in donker thema —\ elke variant werkt verplicht in beide.]
  ],
  [
    #kader(SHOT + "v6-grijs.png", 118mm)
    #bijschrift[6 Bubble in grijswaarden —\ de kleurenblindtoets.]
  ],
  [
    #set text(size: 9.5pt)
    #text(font: "HOLONline", size: 12pt, fill: inkt)[Wat deze twee toetsen aantonen] #v(1mm)
    Elke kolom is in *beide thema's* gemeten (de contrastkolom op pagina 4 toont licht én donker) en in *grijswaarden* gefotografeerd. De afspraak „kleur draagt nooit alleen" blijkt te houden: actieve staat is overal vulling *plus* gewicht, onderstreep of vinkje, en de zonneserie onderscheidt zich ook grijs door haar vlakvulling.
    #v(2mm)
    #text(font: "HOLONline", size: 12pt, fill: inkt)[En wat ze niet aantonen] #v(1mm)
    Een schermafdruk bewijst geen taaksucces, en een tooltip is geen label. Of iconen zonder woord leerbaar zijn, of de zin vindbaar is, of de brush prettig sleept — dat vraagt mensen, geen pagina. Alle 33 beelden zijn vers uit het levende lab geschoten, op dubbele resolutie, licht, donker en grijs.
  ])

#pagebreak()
// =====================================================================
// PAGINA 11 — WAAR IK ZELF STA
// =====================================================================
#paginakop("Waar ik zelf sta", "Drie sporen die ik het toetsen waard vind — en wat er sowieso kan")
#grid(columns: (1fr, 96mm), column-gutter: 8mm,
  [
    #set text(size: 10pt)
    Mijn vorige advies wees te vroeg één winnaar aan; dat doe ik niet nog eens. Wat ik wél zie, met de metingen ernaast:

    #v(2mm)
    #let proto(l, titel, t) = merkvorm(inset: 3mm)[
      #grid(columns: (auto, 1fr), column-gutter: 3mm,
        text(font: "HolonBLOCK", size: 16pt, fill: teal)[#l],
        [#text(font: "HOLONline", size: 11.5pt, fill: inkt)[#titel]
         #v(0.8mm)
         #text(size: 9.5pt, t)])
    ]
    #proto("A", "Navigator-drager met Ledger-stilte", [2 heeft het sterkste periode-verhaal (grafiek op 70 px, presets als magneten, toetsenbord compleet); 7 bewijst dat de rest van de kolom zonder dozen kan. Samen: de strook van 2 onder de typografie van 7.])
    #v(2mm)
    #proto("B", "Sentence als compactheidskampioen mét woorden", [530 px met de grootste grafiek, en alles blijft in taal. De open vraag is vindbaarheid van de zin-als-knop — precies wat een middag met vijf modelleurs beantwoordt.])
    #v(2mm)
    #proto("C", "De hybride, uit respect voor de tegenlezing", [1 is hun architectuur op onze tokens. Twee onafhankelijke ontwerpers verdienen een eerlijke driekamp — niet twee smaken van mijzelf tegen elkaar.])
    #v(3mm)
    #merkvorm(fill: tealtint, inset: 3mm)[
      #text(size: 9.5pt)[*De beslistoets, onveranderd:* drie prototypes, vijf modelleurs, elk drie taken, één middag. De meetlat: tijd tot de eerste juiste interpretatie · foutherstel · kunnen benoemen wat het paneel nu toont. Geen stemming over elf beelden — een stemming beloont nieuwigheid, geen taakprestatie.]
    ]
  ],
  [
    #kicker("Wat er sowieso kan, los van elke keuze")
    #v(2mm)
    #set text(size: 9.5pt)
    #let r(t) = [#text(fill: teal)[✓] #h(0.4em) #t #v(1.6mm)]
    #r[*Geel reserveren voor de rekenknop.* Het Braun ET66-principe — geel is de éne toets die het resultaat oplevert — geeft de huisstijlkleur eindelijk een taak in plaats van een risico. Vier van de tien doen het al voor.]
    #r[*De Showing-regel invoeren.* Elke keuze in woorden onder of boven de kiezer; hij past ook onder de huidige kolom, vandaag al.]
    #r[*De resolutie-automaat met woordlabel.* „Per hour · auto" met een override is in drie varianten gebouwd en spaart een heel keuzeblok uit — mits de actieve stap altijd benoemd blijft.]
    #r[*De vensterlaag in het model.* De presets-als-bladwijzers zitten nu in het labmodel; wie straks bouwt, hoeft het inzicht niet opnieuw uit te vinden.]
    #v(2mm)
    #text(size: 8.5pt, fill: grijs)[Dit is mijn oog, geen uitslag: het oordeel „af" of „mooi" is aan Auke, en niets hier is door een gebruiker aangeraakt. Alles staat klaar om te testen op `http://localhost:5182` — dubbelklik `design-lab-compact\start.bat`.]
  ])

#pagebreak()
// =====================================================================
// PAGINA 12 — VERANTWOORDING EN COLOFON
// =====================================================================
#paginakop("Verantwoording en colofon", "Hoe dit tot stand kwam")
#grid(columns: (1fr, 108mm), column-gutter: 8mm,
  [
    #text(size: 10pt)[Op 5 augustus draaide dit als één campagne: de drie rapporten van de tegenlezing volledig gelezen; dertien onderzoeksagents over het open web (tijdnavigators, directe zoom, energiedashboards, inspectorpanelen, de klikbare zin, small multiples, icoonbewijs, merk in minimale UI, hoekmotieven, kerncijferstroken, progressive disclosure, scrubbers, simulatietools); elf bouwagents, één per kolom, tegen één gedeeld contract; twee gerichte trimrondes; en de meet- en fotografieronde uit het levende lab — alle beelden vers, op dubbele resolutie, in licht, donker en grijswaarden.]
    #v(2.5mm)
    #text(size: 10pt)[Het lab zelf is wegwerpmateriaal met een geweten: tokens en letters komen live uit de app, het cijferpaneel meet ter plekke, en de map verdwijnt zodra de keuze op papier staat. De twee eerdere rondes (twintig ontwerpen) blijven ernaast staan op 5180 en 5181.]
    #v(3.5mm)
    #merkvorm[
      #text(size: 10pt)[*AI-markering.* Dit document is AI-gegenereerd werk van Lumi, ontwerper-persona van Zenmo. De metingen komen van de levende labpagina; de klik- en toetstellingen zijn tellingen van de bouwers; het oordeel is nog niet door Auke geverifieerd.]
    ]
    #v(4mm)
    #grid(columns: (auto, 1fr), column-gutter: 4mm, align: (left, left + horizon),
      box(width: 26mm, height: 26mm, radius: (bottom-left: 4mm), clip: true, stroke: 1pt + teal, image(PORTRET, width: 26mm)),
      [#text(font: "HOLONline", size: 15pt, fill: teal)[Lumi]#text(size: 11.5pt, fill: teal)[ — en ja, AI.]
       #v(1mm)
       #text(size: 9.5pt, fill: grijs)[ontwerper-persona van Zenmo · 5 augustus 2026]])
  ],
  [
    #kicker("Bronnen")
    #v(2mm)
    #set text(size: 9.5pt)
    #set par(hanging-indent: 3.5mm, spacing: 1.5em)
    #let bron(t) = [#text(fill: teal, weight: 700)[▸] #t #parbreak()]
    #bron[De drie rapporten van de tegenlezing, 4 augustus 2026: `LUX_right_sidebar_design_review.pdf`, `..._interaction_mechanisms_part_2.pdf`, `..._interaction_states_part_3.pdf`.]
    #bron[Highcharts Stock: navigator, range selector en data grouping — highcharts.com/docs/stock.]
    #bron[ECharts `dataZoom` (slider en inside) — echarts.apache.org.]
    #bron[Grafana: tijdbereik, drag-to-zoom en de bucket-regel interval = venster / tekenbreedte — grafana.com/docs.]
    #bron[Quintel Energy Transition Model, `DateSelect` (broncode) — github.com/quintel/etmodel.]
    #bron[W3C WAI-ARIA APG: multi-thumb slider, combobox, menu-button; WCAG 2.2 Target Size en Dragging Movements.]
    #bron[NN/g: icon usability, verborgen navigatie (17% tegen 42%), tooltip-richtlijnen; Wiedenbeck 1999 over icon-only.]
    #bron[LukeW over mad-libs-interfaces; Tufte over sparklines en small multiples; Cockburn e.a. over overview+detail (ACM).]
    #bron[Rams-stichting over Braun-kleurgebruik; GOV.UK Design System over focus states; IBM Carbon over dichtheid.]
    #bron[Het lab: `C:\dev\lux2\design-lab-compact\` — contract, model met vensterlaag, elf kolommen, cijferpaneel.]
  ])

// LUMI · ONTWERPREVIEW — De rechterkolom, twintig manieren
// Liggend A4, huisstijl LUX/Zenmo. Compileren met:
//   typst compile --root C:\ --font-path "C:\lore\personas\lumi\Communicatie assets\HOLON lettertypes" --font-path "C:\dev\p2p\fonts" C:\dev\lux2\design-review\pdf\rechterkolom-review-lumi.typ C:\dev\lux2\design-review\LUX-rechterkolom-review-lumi.pdf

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
#let LOOK = "/dev/lux2/design-review/data/shots/look/"
#let KIES = "/dev/lux2/design-review/data/shots/kies/"
#let ZAAL = "/Users/auke/AppData/Local/Temp/claude/C--lore/1fdb20bb-f340-410d-85ef-c77f0e600c66/scratchpad/shots/schermen-v2/"
#let SCHETS = "/lore/personas/lumi/projecten/lux2/assets/advies-schets-donker.png"
#let PORTRET = "/dev/lux2/design-review/data/portret.png"

// ---------- basis ----------
#set document(title: "De rechterkolom, twintig manieren — Lumi, ontwerpreview", author: "Lumi (Zenmo)")
#set page(
  paper: "a4",
  flipped: true,
  margin: (left: 16mm, right: 12mm, top: 12mm, bottom: 13mm),
  fill: white,
  background: place(left + top, rect(width: 3.2mm, height: 100%, fill: teal)),
  footer: context {
    let p = counter(page).get().first()
    grid(columns: (1fr, auto), align: (left, right),
      text(font: "Source Sans 3", size: 8pt, fill: grijs)[LUMI · ONTWERPREVIEW — De rechterkolom, twintig manieren],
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

// pins: goud = kijk hier (ster), rood = kapot (kruis), teal = observatie (driehoekje)
#let pinkleur(soort) = if soort == "goud" { (geel, inkt) } else if soort == "rood" { (rood, white) } else { (teal, white) }
#let pincirkel(nr, soort) = {
  let (f, t) = pinkleur(soort)
  box(width: 5.6mm, height: 5.6mm, fill: f, stroke: 1.1pt + white, radius: 50%,
    align(center + horizon, text(font: "Source Sans 3", weight: 700, size: 9pt, fill: t, str(nr))))
}
#let pinsym(soort) = if soort == "goud" { text(fill: geel.darken(22%))[★] } else if soort == "rood" { text(fill: rood)[✕] } else { text(fill: teal)[▸] }
#let pinregel(nr, soort, tekst) = grid(columns: (7mm, 1fr), column-gutter: 1.5mm, align: (center, left),
  pincirkel(nr, soort),
  [#pinsym(soort)#h(0.45em)#text(size: 9.5pt, tekst)])

#let kader(pad, h) = box(stroke: 0.6pt + lichtgrijs, radius: (bottom-left: 3mm), clip: true, image(pad, height: h))
#let pinbeeld(pad, h, aspect, pins) = {
  let w = h * aspect
  box(width: w, height: h, stroke: 0.6pt + lichtgrijs, radius: (bottom-left: 3.5mm), clip: true, {
    image(pad, width: w, height: h)
    for (i, p) in pins.enumerate() {
      place(top + left, dx: p.at(0) * w - 2.8mm, dy: p.at(1) * h - 2.8mm, pincirkel(i + 1, p.at(2)))
    }
  })
}
#let bijschrift(t) = block(above: 1.8mm, text(size: 9pt, fill: grijs, t))

#let chip(t, plus) = box(inset: (x: 2.2mm, y: 1.3mm), radius: (bottom-left: 2mm),
  fill: if plus { tealtint } else { none },
  stroke: if plus { none } else { 0.7pt + lichtgrijs },
  text(size: 9pt, fill: if plus { teal.darken(12%) } else { inkt })[#if plus [+] else [−] #t])
#let chips(label, items, plus) = grid(columns: (14mm, 1fr), column-gutter: 2mm, align: (left, left),
  text(size: 9pt, weight: 700, fill: if plus { teal } else { grijs.darken(20%) }, label),
  for t in items { box(chip(t, plus)); h(1.6mm) })

#let probeer(t) = merkvorm(fill: geel.transparentize(84%), hoek: 3.5mm)[
  #text(fill: geel.darken(22%))[★]#h(0.5em)#text(size: 10pt)[*Probeer het:* #t]]

#let rondelabel(t) = block(below: 3mm, grid(columns: (auto, 1fr), column-gutter: 3mm, align: (left + horizon, horizon),
  kicker(t), line(length: 100%, stroke: 0.7pt + lichtgrijs)))

// staafje kolomhoogte, maat tegen het maximum (1.312 px, B Material)
#let hoogtebalk(px, label) = {
  let frac = px / 1312
  stack(spacing: 1.1mm,
    block(width: 100%, height: 2mm, fill: lichtgrijs.lighten(35%), radius: 1mm,
      align(left, block(width: frac * 100%, height: 2mm, fill: teal, radius: 1mm))),
    text(size: 9pt, fill: grijs)[#label px])
}

// tegel voor de grids
#let looktegel(pad, rang, naam, tekst, px, pxstr, mark: none) = merkvorm(inset: 2.6mm)[
  #set par(spacing: 0.7em)
  #box(width: 100%, height: 32mm, align(center, kader(pad, 32mm)))
  #v(1.4mm)
  #text(font: "HolonBLOCK", size: 11pt, fill: teal)[#rang]
  #h(0.5em)#text(font: "HOLONline", size: 11.5pt, fill: inkt)[#naam]
  #if mark != none [ #h(0.4em)#pinsym(mark) ]
  #v(0.2mm)
  #box(width: 100%, height: 13.5mm, text(size: 9pt, tekst))
  #hoogtebalk(px, pxstr)
]
#let kiestegel(pad, rang, naam, hint, tekst, mark: none) = merkvorm(inset: 2.6mm)[
  #set par(spacing: 0.7em)
  #box(width: 100%, height: 29mm, align(center, kader(pad, 29mm)))
  #v(1.4mm)
  #text(font: "HolonBLOCK", size: 11pt, fill: teal)[#rang]
  #h(0.5em)#text(font: "HOLONline", size: 11.5pt, fill: inkt)[#naam]
  #if mark != none [ #h(0.4em)#pinsym(mark) ]
  #v(0.2mm)
  #text(size: 9pt, fill: teal.darken(12%))[„#hint”]
  #v(0.5mm)
  #box(width: 100%, height: 14mm, text(size: 9pt, tekst))
]

// kaart voor het verdict
#let podiumkaart(pad, nr, letter, naam, tekst) = merkvorm(inset: 3mm)[
  #grid(columns: (auto, 1fr), column-gutter: 3mm,
    kader(pad, 51mm),
    [#text(font: "HolonBLOCK", size: 19pt, fill: teal)[#nr]
     #v(0.8mm)
     #text(font: "HOLONline", size: 13pt, fill: inkt)[#letter · #naam]
     #v(1.4mm)
     #text(size: 9.5pt, tekst)])
]

// steelgoedkaart
#let steelkaart(titel, bron, tekst) = merkvorm(inset: 3.2mm)[
  #text(fill: geel.darken(22%), size: 12pt)[★]
  #v(0.8mm)
  #text(font: "HOLONline", size: 12pt, fill: inkt)[#titel]
  #v(0.6mm)
  #text(size: 9pt, fill: teal, weight: 700)[#bron]
  #v(1.2mm)
  #text(size: 9.5pt, tekst)
]

// tegenlezingkaart
#let tegenkaart(nr, titel, tekst) = merkvorm(inset: 3.2mm)[
  #text(font: "HolonBLOCK", size: 14pt, fill: teal)[#nr]
  #h(0.6em)#text(font: "HOLONline", size: 12pt, fill: inkt)[#titel]
  #v(1.4mm)
  #text(size: 9.5pt, tekst)
]

// =====================================================================
// PAGINA 1 — OMSLAG
// =====================================================================
#page(footer: none)[
  // volle hoogte rechts: J Rail, de drager van het advies
  #place(top + right, dx: 12mm, dy: -12mm, image(LOOK + "j-light.png", height: 210mm))
  #v(6mm)
  #kicker("Lumi · Ontwerpreview")
  #v(3mm)
  #text(font: "HOLONline", size: 33pt, fill: teal, hyphenate: false)[De rechterkolom,\ twintig manieren]
  #v(3.5mm)
  #line(length: 34mm, stroke: 2.4pt + geel)
  #v(4.5mm)
  #box(width: 172mm, text(size: 12pt)[Twee rondes van elf uitvoeringen — de look en het kiezen — drie rapporten van een tegenlezer, en één advies. Bekeken met ogen, code en metingen, in licht en donker.])
  #v(2.5mm)
  #text(size: 10pt, fill: grijs)[4–5 augustus 2026 · antwoord op de tegenlezing van 4 augustus]
  #v(1fr)
  #merkvorm(fill: teal, w: 180mm, inset: 4.5mm, hoek: 5mm)[
    #text(font: "HOLONline", size: 9.5pt, tracking: 2.1pt, fill: geel)[DE KERN]
    #v(1.6mm)
    #text(size: 11.5pt, fill: white)[Neem *J Rail* als drager, geef die rail het kijken-vóór-kiezen van *Q Scan*, en laat elke railregel zelf informatie dragen zoals *O Matrix*. Woorden naast iconen.]
  ]
  #v(2.5mm)
  #text(size: 9pt, fill: grijs)[Rechts: J Rail in de lichte modus — de drager van het advies.]
]

// =====================================================================
// PAGINA 2 — HET OORDEEL IN ÉÉN BLIK
// =====================================================================
#paginakop("Het oordeel", "Twee rondes, twee podia")
#box(width: 235mm, text(size: 10.5pt)[Ronde 1 vroeg hoe de kolom eruitziet, ronde 2 hoe je kiest. Er staan hier geen puntenscores: *de volgorde plus het argument is het oordeel* — een getal zou precisie veinzen die één kijkronde niet heeft.])
#v(3.5mm)
#rondelabel("Ronde 1 · de look")
#grid(columns: (1fr, 1fr, 1fr), column-gutter: 4mm,
  podiumkaart(LOOK + "j-light.png", "1", "J", "Rail", [De lijst die meegroeit: een tiende grafiek is een regel, geen restrij.]),
  podiumkaart(LOOK + "e-light.png", "2", "E", "Ledger", [De mooiste stilte — met het verkeerde accent; herstel is één hertinting.]),
  podiumkaart(LOOK + "c-light.png", "3", "C", "Cupertino", [Kalm en verzorgd, maar het leest als Apple, niet als LUX.]))
#v(4mm)
#rondelabel("Ronde 2 · het kiezen")
#grid(columns: (1fr, 1fr, 1fr), column-gutter: 4mm,
  podiumkaart(KIES + "q-light.png", "1", "Q", "Scan", [Kijken vóór kiezen: alle negentien keuzes open in veertig procent van de hoogte.]),
  podiumkaart(KIES + "o-light.png", "2", "O", "Matrix", [De kiezer ís de informatie: 36 minigrafiekjes, één klik zet twee assen.]),
  podiumkaart(KIES + "now-light.png", "3", "0", "Now", [De maat der dingen: woorden, alles open — en 21 knoppen die om aandacht vragen.]))

#pagebreak()
// =====================================================================
// PAGINA 3 — CONTEXT EN METHODE
// =====================================================================
#paginakop("Context en methode", "Geleefd, niet bekeken")
#grid(columns: (1fr, 122mm), column-gutter: 8mm,
  [
    #text(size: 10.5pt)[De rechterkolom leeft niet alleen: hij hangt naast een kaart, in een app met drie panelen — scenario's links, de kaart in het midden, uitkomsten rechts. *De kaart is het primaire werkvlak*; de kolom moet helpen duiden zonder het luidste object op het scherm te worden. Dat criterium ontbrak in mijn eerste kijkronde. De tegenlezing maakte het scherp, en ik neem het over.]
    #v(2.5mm)
    Dit oordeel is geleefd in plaats van bekeken. Twee levende labs draaien alle uitvoeringen als echte pagina's met echte tokens — de kleur- en maatconstanten van de huisstijl — in licht én donker. Daarnaast: 24 onafhankelijke code-analyses (twaalf per ronde), een eigen kijkronde in beide thema's, en een schoonheidsraad van zes die alleen naar rust en verhouding keek.
    #v(2.5mm)
    Het lab scheidt *gemeten* van *geclaimd*. Contrasten, knopmaten en kolomhoogtes zijn live gemeten in de draaiende pagina; de klik- en toetsaantallen van de kiesvarianten zijn claims van hun makers. Dat onderscheid loopt door het hele document.
    #v(3.5mm)
    #merkvorm[
      #text(size: 10pt)[*De grens van dit oordeel:* nog geen gebruiker. Alles hier is gezien met ogen, code en meetlat — nog niet met vijf modelleurs achter het scherm. De beslistoets op pagina 16 zet dat recht.]
    ]
  ],
  [
    #kader(ZAAL + "scherm-1-wand-opening.png", 93mm)
    #bijschrift[De levende presentatie, openingsscherm van ronde 1: vier looks uitgelicht, elke variant klikbaar en speelbaar.]
    #v(3mm)
    #merkvorm(inset: 3mm)[
      #kicker("Gemeten in het lab", kleur: teal)
      #v(1.5mm)
      #set text(size: 9.5pt)
      #grid(columns: (auto, 1fr), column-gutter: 4mm, row-gutter: 1.7mm,
        [breedte], [alle kolommen 440 px, nergens zijwaarts scrollen],
        [tekstcontrast], [laagste 4,86 : 1 (vloer 4,5) — contrast is de helderheidsverhouding tekst-achtergrond],
        [randcontrast], [laagste 3,01 : 1 (vloer 3,0)],
        [klikdoelen], [elk bedieningselement 24 × 24 px of groter],
        [kolomhoogte], [653 px (A) tot 1.247 px (B); vandaag 910])
    ]
  ])

#pagebreak()
// =====================================================================
// PAGINA 4 — RONDE 1 · Nº 1: J RAIL
// =====================================================================
#grid(columns: (74mm, 1fr), column-gutter: 8mm,
  pinbeeld(LOOK + "j-light.png", 176mm, 0.4207, ((0.16, 0.30, "goud"), (0.63, 0.075, "teal"))),
  [
    #kicker("Ronde 1 · de look — nummer 1 van elf")
    #v(2mm)
    #grid(columns: (auto, auto), column-gutter: 3.5mm, align: bottom,
      text(font: "HolonBLOCK", size: 32pt, fill: teal)[J],
      text(font: "HOLONline", size: 24pt, fill: inkt)[Rail])
    #v(2.5mm)
    #text(font: "HOLONline", size: 15pt, fill: teal)[De lijst die meegroeit.]
    #v(2.5mm)
    #text(size: 10.5pt)[Een tiende grafiek is hier een regel, geen restrij. J is de enige look die alle vier mijn criteria tegelijk haalt: stil, merkvast — teal, huisletters, afgeronde hoeken — en met gerepareerde contrasten. De verticale grafiekenlijst maakt de randvoorwaarde structureel waar: informatie valt nooit weg, ze wordt mooier ontsloten.]
    #v(2mm)
    #text(size: 9.5pt)[Het oude argument („een zevende knop is gratis") verviel met teamafspraak A-41 — maar A-42 schafte juist de knoppenlimiet af. Een lijst schaalt; een knoppenrij niet.]
    #v(3.5mm)
    #kicker("Kijk hier — de pins op het beeld")
    #v(2mm)
    #pinregel(1, "goud", [Verticaal: nummer 7, 8 en 9 passen er gewoon bij.])
    #v(1.5mm)
    #pinregel(2, "teal", [Teal, huisletters, ronde hoeken — het merk blijft heel.])
    #v(3.5mm)
    #chips("Sterk", ("schaalt", "merkvast", "rustig"), true)
    #v(1.6mm)
    #chips("Zwak", ("vraagt uitleg aan bestaande gebruikers",), false)
    #v(3mm)
    #text(size: 9.5pt, fill: grijs)[Gemeten aan de labafdruk: 1.046 px hoog, tegen 960 voor de huidige kolom — iets langer, veel meer lucht.]
  ])

#pagebreak()
// =====================================================================
// PAGINA 5 — RONDE 1 · Nº 2: E LEDGER
// =====================================================================
#grid(columns: (65mm, 1fr), column-gutter: 8mm,
  pinbeeld(LOOK + "e-light.png", 176mm, 0.3651, ((0.60, 0.50, "goud"), (0.78, 0.065, "rood"))),
  [
    #kicker("Ronde 1 · de look — nummer 2 van elf")
    #v(2mm)
    #grid(columns: (auto, auto), column-gutter: 3.5mm, align: bottom,
      text(font: "HolonBLOCK", size: 32pt, fill: teal)[E],
      text(font: "HOLONline", size: 24pt, fill: inkt)[Ledger])
    #v(2.5mm)
    #text(font: "HOLONline", size: 15pt, fill: teal)[De mooiste stilte.]
    #v(2.5mm)
    #text(size: 10.5pt)[Geen dozen, grote stille cijfers, lucht die werkt. Twee kosten. Het accent is indigo in plaats van teal — herstel is één hertinting van de tokens, klein werk. En de rust is deels gekocht met hoogte: 1.205 px op de afdruk, de op één na langste.]
    #v(2mm)
    #text(size: 9.5pt)[Mijn hart zegt E, mijn hoofd zegt J: E's stilte is te koop met één hertinting, maar J is morgen al merkvast, toegankelijk én toekomstvast. In het advies neemt de rail E's stille kerncijfers gewoon mee.]
    #v(3.5mm)
    #kicker("Kijk hier — de pins op het beeld")
    #v(2mm)
    #pinregel(1, "goud", [Cijfers ademen; geen kader nodig.])
    #v(1.5mm)
    #pinregel(2, "rood", [Indigo in plaats van teal — één hertinting en het is van ons.])
    #v(3.5mm)
    #chips("Sterk", ("kalm", "grote cijfers"), true)
    #v(1.6mm)
    #chips("Zwak", ("merkkleur weg", "hoog"), false)
    #v(3mm)
    #text(size: 9.5pt, fill: grijs)[Gemeten aan de labafdruk: 1.205 px hoog.]
  ])

#pagebreak()
// =====================================================================
// PAGINA 6 — RONDE 1 · Nº 3: C CUPERTINO
// =====================================================================
#grid(columns: (69mm, 1fr), column-gutter: 8mm,
  pinbeeld(LOOK + "c-light.png", 176mm, 0.3904, ((0.72, 0.325, "teal"),)),
  [
    #kicker("Ronde 1 · de look — nummer 3 van elf")
    #v(2mm)
    #grid(columns: (auto, auto), column-gutter: 3.5mm, align: bottom,
      text(font: "HolonBLOCK", size: 32pt, fill: teal)[C],
      text(font: "HOLONline", size: 24pt, fill: inkt)[Cupertino])
    #v(2.5mm)
    #text(font: "HOLONline", size: 15pt, fill: teal)[Kalm, maar van iemand anders.]
    #v(2.5mm)
    #text(size: 10.5pt)[Verzorgd tot in de details — en het leest als Apple: schuifschakelaars, grote afrondingen, systeemblauw. Ont-Applen kan, maar dan blijft er weinig eigens over. Als derde plek is dat precies de les: kalmte is te leren van C, identiteit niet.]
    #v(3.5mm)
    #kicker("Kijk hier — de pin op het beeld")
    #v(2mm)
    #pinregel(1, "teal", [Schuifschakelaar en iOS-blauw: geleend gezicht.])
    #v(3.5mm)
    #chips("Sterk", ("verzorgd", "zacht"), true)
    #v(1.6mm)
    #chips("Zwak", ("geleende identiteit",), false)
    #v(3mm)
    #text(size: 9.5pt, fill: grijs)[Gemeten aan de labafdruk: 1.127 px hoog.]
  ])

#pagebreak()
// =====================================================================
// PAGINA 7 — RONDE 1 · DE OVERIGE ACHT
// =====================================================================
#paginakop("Ronde 1 · de look — plaats 4 tot en met 11", "Van merkmaximum tot poster")
#grid(columns: (1fr, 1fr, 1fr, 1fr), column-gutter: 4mm, row-gutter: 4mm,
  looktegel(LOOK + "now-light.png", "4", "Now", [Merkvast en volledig — maar een dozijn kaders zonder betekenis, en de enige gemeten vloerfout: de ⓘ-knop.], 960, "960", mark: "rood"),
  looktegel(LOOK + "g-light.png", "5", "Swiss", [Drukwerkdiscipline met een slimme legenda; zwart als keuzekleur en kapitalen overal.], 1029, "1.029"),
  looktegel(LOOK + "b-light.png", "6", "Material", [Kapt niets af en heeft de beste knopmaten; de langste van allemaal, en het leest als Google.], 1312, "1.312"),
  looktegel(LOOK + "d-light.png", "7", "Carbon", [Stevig en duidelijk; de vierkante hoeken heropenen een gesloten teamkeuze.], 1174, "1.174"),
  looktegel(LOOK + "f-light.png", "8", "Console", [De meeste lijnen van alle elf: vier kopstrippen zonder nieuwe informatie.], 877, "877"),
  looktegel(LOOK + "i-light.png", "9", "Tufte", [Directe labels als juweel — maar de enige die informatie wist: acht van twaalf maandletters weg.], 919, "919"),
  looktegel(LOOK + "a-light.png", "10", "Terminal", [Dichtheidskampioen met een briljante cijfertabel; 10 px tekst, mono, nul merk.], 723, "723"),
  looktegel(LOOK + "h-light.png", "11", "Blocks", [Geel doet eindelijk mee — en schreeuwt door de hele kolom.], 1045, "1.045"))
#v(2.5mm)
#text(size: 9pt, fill: grijs)[Staafjes: hoogte van de labafdruk op 440 px breed, geschaald op de langste (B, 1.312 px). Het lab mat de kolommen zelf op 653 px (A) tot 1.247 px (B), met vandaag op 910; de afdruk telt de koprand van het lab mee. ✕ = gemeten vloerfout.]

#pagebreak()
// =====================================================================
// PAGINA 8 — RONDE 2 · Nº 1: Q SCAN
// =====================================================================
#grid(columns: (92mm, 1fr), column-gutter: 8mm,
  pinbeeld(KIES + "q-light.png", 172mm, 0.5359, ()),
  [
    #kicker("Ronde 2 · het kiezen — nummer 1 van elf")
    #v(2mm)
    #grid(columns: (auto, auto), column-gutter: 3.5mm, align: bottom,
      text(font: "HolonBLOCK", size: 32pt, fill: teal)[Q],
      text(font: "HOLONline", size: 24pt, fill: inkt)[Scan])
    #v(2.5mm)
    #text(font: "HOLONline", size: 15pt, fill: teal)[Kijken vóór kiezen.]
    #v(2.5mm)
    #text(size: 9.5pt, fill: grijs)[De meetlat van deze ronde, zwaarste eerst: alles blijft bereikbaar, raadbaarheid (herkennen wint van terugroepen — wij zijn modelleurs die af en toe kiezen), rust, efficiëntie, toegankelijkheid.]
    #v(2.5mm)
    #text(size: 10.5pt)[Alle negentien keuzes staan open in veertig procent van de huidige hoogte, en aanwijzen toont de grafiek al vóór je klikt; weglopen zet alles terug. Niets verstopt, en verkennen is gratis — het paneel antwoordt terwijl je nog twijfelt.]
    #v(2.5mm)
    #probeer[wijs over de rij — het paneel volgt je vinger.]
    #v(2.5mm)
    #chips("Sterk", ("niets verstopt", "gratis verkennen"), true)
    #v(1.6mm)
    #chips("Zwak", ("iconen zonder woorden vragen leertijd", "aanwijzen (hover) bestaat niet op aanraakschermen"), false)
    #v(2.5mm)
    #text(size: 9.5pt)[En één risico dat vóór adoptie herijkt moet worden: de previewsnelheid leunt op het neprekenmodel van het lab. Het echte model kost ongeveer 300 ms per grafiek — voelt de preview dan nog steeds gratis?]
  ])

#pagebreak()
// =====================================================================
// PAGINA 9 — RONDE 2 · Nº 2: O MATRIX
// =====================================================================
#grid(columns: (75mm, 1fr), column-gutter: 8mm,
  pinbeeld(KIES + "o-light.png", 172mm, 0.4361, ()),
  [
    #kicker("Ronde 2 · het kiezen — nummer 2 van elf")
    #v(2mm)
    #grid(columns: (auto, auto), column-gutter: 3.5mm, align: bottom,
      text(font: "HolonBLOCK", size: 32pt, fill: teal)[O],
      text(font: "HOLONline", size: 24pt, fill: inkt)[Matrix])
    #v(2.5mm)
    #text(font: "HOLONline", size: 15pt, fill: teal)[De kiezer ís de informatie.]
    #v(2.5mm)
    #text(size: 10.5pt)[Het dapperste idee van de ronde: de keuzeruimte zelf wordt informatie. Echte minigrafiekjes in alle 36 cellen — negen grafiekrijen maal vier periodekolommen — en één klik zet grafiek én periode tegelijk. Niets onbereikbaar, en als enige verlaagt O het aantal handelingen.]
    #v(2mm)
    #text(size: 9.5pt)[De prijs: het hoogste blok van de ronde, het volledige raster oogt met 49 cellen druk, en een misklik zet stilzwijgend twee dingen tegelijk. Als hoofdweg te veel; als inzicht onbetaalbaar — dat inzicht verhuist in het advies naar de railregels.]
    #v(2.5mm)
    #probeer[klik waar de rij Opslag de kolom winterweek kruist.]
    #v(2.5mm)
    #chips("Sterk", ("antwoordt vóór je klikt", "minste handelingen"), true)
    #v(1.6mm)
    #chips("Zwak", ("hoog blok", "49 cellen ogen druk", "misklik zet twee dingen"), false)
  ])

#pagebreak()
// =====================================================================
// PAGINA 10 — RONDE 2 · Nº 3: 0 NOW
// =====================================================================
#grid(columns: (81mm, 1fr), column-gutter: 8mm,
  pinbeeld(KIES + "now-light.png", 172mm, 0.4661, ()),
  [
    #kicker("Ronde 2 · het kiezen — nummer 3 van elf")
    #v(2mm)
    #grid(columns: (auto, auto), column-gutter: 3.5mm, align: bottom,
      text(font: "HolonBLOCK", size: 32pt, fill: teal)[0],
      text(font: "HOLONline", size: 24pt, fill: inkt)[Now])
    #v(2.5mm)
    #text(font: "HOLONline", size: 15pt, fill: teal)[Woorden, alles open.]
    #v(2.5mm)
    #text(size: 10.5pt)[De controlegroep — en meteen de maat der dingen. Als enige werkt 0 Now volledig met woorden en is daarmee maximaal raadbaar; niets is verstopt. De prijs is bekend: 21 open bedieningselementen die allemaal om aandacht vragen, en elke aanraking voert meteen uit — verkennen zonder gevolgen bestaat hier niet.]
    #v(2mm)
    #text(size: 9.5pt)[Dat een derde plek voor „wat er al staat" geen schande is, zegt vooral iets over de uitdagers: wie de kolom wil vervangen, moet dít verslaan op raadbaarheid — niet alleen op rust.]
    #v(2.5mm)
    #probeer[lees de woorden en klik ze aan.]
    #v(2.5mm)
    #chips("Sterk", ("maximaal raadbaar", "niets verstopt"), true)
    #v(1.6mm)
    #chips("Zwak", ("21 open bedieningselementen", "elke aanraking voert meteen uit"), false)
  ])

#pagebreak()
// =====================================================================
// PAGINA 11 — RONDE 2 · DE OVERIGE ACHT
// =====================================================================
#paginakop("Ronde 2 · het kiezen — plaats 4 tot en met 11", "Van chips tot draaiwiel")
#grid(columns: (1fr, 1fr, 1fr, 1fr), column-gutter: 4mm, row-gutter: 4mm,
  kiestegel(KIES + "s-light.png", "4", "Facets", [Druk + en bouw je keuze op.], [De keuze als chips — kleine verwijderbare blokjes; per facet terug te draaien, maar subtiel tot onzichtbaar voor nieuwkomers.]),
  kiestegel(KIES + "k-light.png", "5", "Palette", [Druk / en typ „st" voor Opslag.], [Adembenemend rustig; in rust zie je niet wat er te kiezen valt — terugroepen in plaats van herkennen.]),
  kiestegel(KIES + "n-light.png", "6", "Drill", [Klik een icoon en beantwoord de vraag.], [Kleinste nette voetafdruk; één vraag tegelijk is traag voor wie vergelijkt.]),
  kiestegel(KIES + "r-light.png", "7", "Keys", [Druk ; dan g, dan s.], [Snelste toetsenpad en het leert zichzelf; per muis de traagste, en toetsreeksen zijn een nichegewoonte.]),
  kiestegel(KIES + "t-light.png", "8", "Peek", [Houd een tegel vast en sleep omlaag.], [Herkenbaar gebaar — maar een verkennende tik verandert al iets, en de negen grafieken staan nooit samen op het scherm.]),
  kiestegel(KIES + "p-light.png", "9", "Dial", [Sleep het grote wiel opzij.], [Tactiel en zelfs mooi; vijf van de negen grafieken blijven onzichtbaar tot je ontdekt dat het wiel draait.]),
  kiestegel(KIES + "l-light.png", "10", "Radial", [Houd de hub vast en beweeg naar buiten.], [Knap gebouwd, kleinste voetafdruk — en het heeft een eigen handleiding nodig; de ring bedekt het resultaat.]),
  kiestegel(KIES + "m-light.png", "11", "Direct", [Klik een kerngetal voor zijn grafiek.], [De mooiste gedachte, met een gat: resolutie is onbereikbaar en drie van de twaalf combinaties bestaan niet.], mark: "rood"))
#v(3mm)
#grid(columns: (1fr, 1fr), column-gutter: 4mm,
  merkvorm(inset: 3mm)[
    #pinsym("rood")#h(0.5em)#text(size: 9.5pt)[*De harde randvoorwaarde:* informatie valt nooit weg, ze wordt hooguit mooier ontsloten. M Direct valt daarop af — geen leerprobleem, een diskwalificatie.]
  ],
  merkvorm(inset: 3mm)[
    #pinsym("teal")#h(0.5em)#text(size: 9.5pt)[*Geclaimd tegen gemeten:* de klik- en toetsaantallen van deze ronde zijn claims van de makers; alleen knopmaat, contrast, open bedieningselementen en hoogte zijn live gemeten.]
  ])

#pagebreak()
// =====================================================================
// PAGINA 12 — STEELGOED EN PARELS
// =====================================================================
#paginakop("Steelgoed en parels", "Wat mee moet, wie er ook wint")
#box(width: 240mm, text(size: 10.5pt)[Een ranglijst gooit negen van de elf weg; een ontwerper niet. Dit zijn de vondsten die elke uitkomst verdient — stuk voor stuk token- en componentwerk, geen verbouwing.])
#v(3.5mm)
#grid(columns: (1fr, 1fr, 1fr, 1fr), column-gutter: 4mm, row-gutter: 4mm,
  steelkaart("Kerncijfertabel", "uit A Terminal", [Zes rechtslijnende getallen in 120 px hoogte waar de tegels er 250 kosten.]),
  steelkaart("Directe grafieklabels", "uit I Tufte", [De naam bij de lijn zelf; de legenda hoeft alleen nog waarden en aandelen te dragen.]),
  steelkaart("Gevuld/open-legenda", "uit G Swiss", [Betekenisverschil zonder kleur: gevulde markers tegen open markers.]),
  steelkaart("Banner als knop", "uit D Carbon en F Console", [De grijze balk ís de rekenknop — zo zie je dat niets vanzelf rekent.]),
  steelkaart("Showing-regel", "ronde 2, alle varianten", [Elke keuze in woorden onder de kiezer; de goedkoopste verzekering tegen icoonverwarring.]),
  steelkaart("Snelle tooltip", "ronde 2", [Het zwevende naamvenstertje: direct bij toetsfocus, instelbaar bij aanwijzen — huisstandaard zodra iconen woorden vervangen.]),
  steelkaart("Resultaatkop met ondertitel", "ronde 2", [„Energy · How supply and demand run through time" — elke grafiek krijgt context bij zijn naam.]),
  merkvorm(inset: 3.2mm, fill: white, stroke: 0.8pt + lichtgrijs)[
    #text(size: 12pt, fill: teal)[▸]
    #v(0.8mm)
    #text(font: "HOLONline", size: 12pt, fill: inkt)[Waarom dit lijstje]
    #v(1.4mm)
    #text(size: 9.5pt)[Alles hierboven kan vandaag al in de tokens en componenten mee — los van welke drager of welk kiesmechanisme het wordt.]
  ])

#pagebreak()
// =====================================================================
// PAGINA 13 — DE TEGENLEZING · WAT ZIJ STERK DOEN
// =====================================================================
#paginakop("De tegenlezing · 1 van 2", "Wat de drie rapporten sterk doen")
#box(width: 250mm, text(size: 10.5pt)[Op 4 augustus verschenen drie rapporten van een andere ontwerper over hetzelfde materiaal: een look-review van elf varianten (hun winnaar: V5), een mechanismen-review van dertien kiesconcepten, en een eigen getekend tegenvoorstel. Dit is mijn lezing van die tegenlezing — met respect, want er valt veel te halen.])
#v(3.5mm)
#grid(columns: (1fr, 1fr, 1fr), column-gutter: 4mm, row-gutter: 4mm,
  tegenkaart("1", "In context wegen", [De kolom hangt naast een kaart, en de kaart blijft primair: het paneel mag pas opvallen als er iets te melden valt. Dit criterium miste in mijn eerste ronde — overgenomen, met naam en toenaam.]),
  tegenkaart("2", "Uiterlijk en kiezen gescheiden", [Zij splitsen look en mechanisme in aparte rapporten — dezelfde snit als onze twee rondes. Onafhankelijk van elkaar kwamen beide lezingen bij hetzelfde mes uit.]),
  tegenkaart("3", "Het topologie-principe", [De kern van hun deel 2: het mechanisme moet de vorm van de keuze spiegelen — tabs voor stabiele domeinen, galerij met preview voor visuele uitkomsten, stapsgewijze knop voor geordende waarden — met de klikbare Showing-zin als spil. Verwant aan mijn advies.]),
  tegenkaart("4", "Methodediscipline", [Gewichten expliciet, aannames benoemd, „een statisch beeld bewijst geen taaksucces", en de toegankelijkheidsrichtlijn WCAG netjes als bron aangehaald.]),
  tegenkaart("5", "Niet stemmen over elf beelden", [„Laat het team niet kiezen uit elf losse plaatjes; zo'n stemming beloont nieuwigheid boven taakprestatie." Dezelfde les die ik uit mijn eigen leerronde trok.]),
  tegenkaart("6", "Deel 3 is een echt tegenvoorstel", [Zes-icoonbalk, klikbare zin, keuze binnen bereik van één knop, universeel zoeken — getekend in onze eigen letters. Dit is geen kritiek maar een ontwerp, en het verdient een plek in de beslistoets.]))
#v(5mm)
#merkvorm(fill: tealtint, inset: 3.4mm)[
  #text(size: 10.5pt)[*Hun centrale aanbeveling* — „kies niet één mechanisme; bouw een hybride met één interactiecontract" — is dezelfde route als de mijne. Waar wij uiteenlopen staat op de volgende pagina; wat er samenvalt, maakt het advies sterker dan elk van beide alleen.]
]

#pagebreak()
// =====================================================================
// PAGINA 14 — DE TEGENLEZING · WAAR IK ANDERS OORDEEL
// =====================================================================
#paginakop("De tegenlezing · 2 van 2", "Waar ik anders oordeel — en waar we samenkomen")
#grid(columns: (1fr, 118mm), column-gutter: 8mm,
  [
    #set text(size: 9.8pt)
    #text(font: "HOLONline", size: 12pt, fill: inkt)[Meetbasis] #v(1mm)
    Zij bekeken stilstaande schermafdrukken op ongelijke schaal; wij draaien levende labs met metingen. Sommige van hun feiten wankelen daardoor: hun variant 3 zou de globale modus missen en de legenda maar twee lijnen tonen — beide zijn artefacten van de aangeleverde stand-in. Alle varianten delen hetzelfde skelet.
    #v(2.5mm)
    #text(font: "HOLONline", size: 12pt, fill: inkt)[De winnaar] #v(1mm)
    Hun V5 is onze D Carbon — logisch onder hún gewichten (fit en dichtheid 25 procent, schoonheid amper). Maar het team koos al collectief voor afgeronde hoeken, en D heropent dat besluit: context die zij niet hadden. Hun V11 is onze J Rail, geparkeerd „voor het interactiegesprek" — terwijl afspraak A-42 (geen knoppenlimiet meer) J's schaalargument juist nú actueel maakt.
    #v(2.5mm)
    #text(font: "HOLONline", size: 12pt, fill: inkt)[Schijnprecisie] #v(1mm)
    Scores van 0 tot 100 op basis van één blik: 85, 82 en 80 liggen binnen de ruis van de methode. En het onderscheid geclaimd/gemeten — de ruggengraat van ons lab — ontbreekt bij hen volledig.
    #v(2.5mm)
    #text(font: "HOLONline", size: 12pt, fill: inkt)[Emotie en merkstem] #v(1mm)
    LUX-fit weegt bij hen 10 procent en meet alleen of er teal in zit — niets over de letters, het gele accent of de toon. Een kolom kan bij hen winnen zonder dat hij van óns is.
  ],
  [
    #merkvorm(inset: 0mm, fill: white, stroke: 0.8pt + lichtgrijs)[
      #block(width: 100%, inset: 3mm, fill: tealtint)[
        #text(fill: teal, weight: 700, size: 10pt)[✓ Waar we samenkomen] #h(1fr) #text(size: 9pt, fill: grijs)[twee onafhankelijke lezingen]
      ]
      #block(width: 100%, inset: (x: 3mm, y: 2.2mm))[
        #set text(size: 9.5pt)
        #let r(t) = [#text(fill: teal)[✓] #h(0.4em) #t #v(1.1mm)]
        #r[Een hybride rond de klikbare *Showing-zin* als spil]
        #r[De matrix als verkenningslaag, niet als hoofdweg]
        #r[Zoekpalet en toetsen als versneller naast een gewone weg]
        #r[Radial, dial en peek niet als hoofdweg]
        #r[Eén interactiecontract: preview, vastleggen en herstel overal gelijk]
        Volgende stap: een prototype in de echte schil, geen losse beelden
      ]
      #block(width: 100%, inset: 3mm, fill: creme)[
        #text(fill: inkt, weight: 700, size: 10pt)[⇄ Waar we uiteenlopen]
      ]
      #block(width: 100%, inset: (x: 3mm, y: 2.2mm))[
        #set text(size: 9.5pt)
        #grid(columns: (31mm, 1fr, 1fr), column-gutter: 2.5mm, row-gutter: 2.8mm,
          text(fill: grijs)[], text(weight: 700, fill: grijs)[zij], text(weight: 700, fill: teal)[ik],
          [winnaar look], [V5 — onze D Carbon], [J Rail — hun V11],
          [meetbasis], [afdrukken, ongelijke schaal], [levende labs, gemeten],
          [cijfers], [scores 0–100 op één blik], [volgorde plus argument],
          [merk en emotie], [teal-aanwezigheid, 10 %], [letters, geel en toon volwaardig])
      ]
    ]
    #v(2.5mm)
    #text(size: 9.5pt)[De convergentie is het nieuws: twee lezingen die elkaar niet kenden, komen uit op dezelfde hybride. Dat maakt het advies sterker dan elk van beide alleen.]
  ])

#pagebreak()
// =====================================================================
// PAGINA 15 — HET ADVIES
// =====================================================================
#paginakop("Het advies", "J als drager, Q als oog, O als inhoud")
#merkvorm(fill: teal, inset: 4mm, hoek: 5mm)[
  #text(font: "HOLONline", size: 9.5pt, tracking: 2.1pt, fill: geel)[IN DRIE ZINNEN]
  #v(1.6mm)
  #text(size: 11pt, fill: white)[Neem *J Rail als drager*: de enige look die rust, merk, toegankelijkheid en toekomst tegelijk levert. Geef die rail de kies-intelligentie van *Q Scan* — aanwijzen previewt, klikken kiest — en O Matrix' inzicht dat de kiezer zelf informatie mag dragen: een kleine *sparkline* (minigrafiekje ter grootte van een woord) per railregel. Houd woorden naast iconen, en neem het steelgoed van pagina 12 mee.]
]
#v(3.5mm)
#grid(columns: (172mm, 1fr), column-gutter: 7mm,
  [
    #box(stroke: 0.6pt + lichtgrijs, radius: (bottom-left: 3.5mm), clip: true, image(SCHETS, width: 172mm))
    #bijschrift[De schets, donker thema: rail met woorden, iconen en sparklines links; parameters met woorden rechts; Showing-regel; directe labels Vraag en Zon aan de lijnen.]
  ],
  [
    #kicker("Wat er in de schets zit")
    #v(2mm)
    #set text(size: 9.5pt)
    #let n(nr, t) = [#text(font: "HolonBLOCK", size: 10pt, fill: teal)[#nr] #h(0.5em) #t #v(1.6mm)]
    #n("1")[Rail links: negen grafiekregels, elk met icoon, wóórd en een sparkline van de huidige selectie — O's idee, getemd tot 24 px per regel.]
    #n("2")[Aanwijzen previewt het resultaatvlak (Q); op aanraakschermen vervalt preview en blijft klikken.]
    #n("3")[Parameters rechts als segmentknoppen met woorden; Showing-regel eronder.]
    #n("4")[Kerncijfers als stil tweekoloms blok (E), met een compacte tabelstand (A) achter de bestaande schakelaar.]
    #n("5")[Directe labels aan de lijnen (I); legenda alleen nog voor waarden, markers gevuld/open (G).]
    #n("6")[De grijze banner blijft de rekenknop (D/F) — niets rekent vanzelf, en dat mag je zien.]
  ])

#pagebreak()
// =====================================================================
// PAGINA 16 — DE BESLISTOETS
// =====================================================================
#paginakop("De beslistoets", "Drie prototypes, vijf modelleurs, één middag")
#grid(columns: (1fr, 96mm), column-gutter: 8mm,
  [
    #text(size: 10.5pt)[Wie dit oordeel wil breken, begint bij de gebruiker — en dat moet ook, want nog geen enkele variant is door een gebruiker aangeraakt. Niet nóg een ronde beelden, maar drie prototypes in de echte schil van de app, naast de echte kaart.]
    #v(3mm)
    #let proto(l, titel, t) = merkvorm(inset: 3mm)[
      #grid(columns: (auto, 1fr), column-gutter: 3mm,
        text(font: "HolonBLOCK", size: 16pt, fill: teal)[#l],
        [#text(font: "HOLONline", size: 11.5pt, fill: inkt)[#titel]
         #v(0.8mm)
         #text(size: 9.5pt, t)])
    ]
    #proto("A", "De V5-hybride van de tegenlezing", [hun architectuur, verzacht volgens hun eigen aanwijzingen — het tegenvoorstel serieus genomen.])
    #v(2mm)
    #proto("B", "De J+Q-rail van dit advies", [rail met woorden, iconen en sparklines; aanwijzen previewt, klikken kiest.])
    #v(2mm)
    #proto("C", "De huidige kolom", [de basislijn — elke winst moet meetbaar zijn tegenover vandaag.])
    #v(3mm)
    #merkvorm(fill: tealtint, inset: 3mm)[
      #text(size: 9.5pt)[*De meetlat, drie vragen:* tijd tot de eerste juiste interpretatie · foutherstel (hoe snel is een misklik teruggedraaid) · kunnen benoemen van de huidige staat („wat toont het paneel nu?"). Vijf modelleurs, elk drie taken, één middag.]
    ]
  ],
  [
    #kader(ZAAL + "scherm-6-voorstel.png", 112mm)
    #bijschrift[Het voorstel in de levende presentatie: J+Q-rail naast de huidige kolom, met de pins als kijkwijzer.]
  ])
#v(3mm)
#merkvorm(inset: 3mm)[
  #text(fill: geel.darken(22%))[★]#h(0.5em)#text(size: 9.5pt)[*Wat er sowieso kan, los van de uitslag:* repareer de ⓘ-knop (22 × 22 px, randcontrast 1,86 : 1 — de enige gemeten vloerfout, staat al op het takenbord) · voer de Showing-regel vandaag in, hij past ook onder de huidige kolom · herijk Q's preview op de echte modelsnelheid (± 300 ms per grafiek) voordat iemand er verliefd op wordt.]
]

#pagebreak()
// =====================================================================
// PAGINA 17 — VERANTWOORDING EN COLOFON
// =====================================================================
#paginakop("Verantwoording en colofon", "Hoe dit oordeel tot stand kwam")
#grid(columns: (1fr, 108mm), column-gutter: 8mm,
  [
    #text(size: 10pt)[In de avond van 4 augustus draaide dit onderzoek als één campagne: ongeveer 130 agents in negen zwermen bouwden de labs, analyseerden de code en maten na, met twee leerrondes waarin de methode zelf werd bijgesteld, en een schoonheidsraad van zes die alleen naar rust en verhouding keek. De kijkronde in licht en donker deed ik zelf.]
    #v(2.5mm)
    #text(size: 10pt)[Presenteren en documenteren zijn twee producten: naast dit document staat de levende presentatie, waarin elke variant klikbaar en speelbaar is. Dit document draagt de volledige redenering — het beeld voorop, het argument ernaast.]
    #v(3.5mm)
    #merkvorm[
      #text(size: 10pt)[*AI-markering.* Dit document is AI-gegenereerd werk van Lumi, ontwerper-persona van Zenmo. Het oordeel is nog niet door Auke geverifieerd; de brondossiers dragen die status in hun kop.]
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
    #bron[De drie rapporten van de tegenlezer, 4 augustus 2026: `LUX_right_sidebar_design_review.pdf`, `LUX_right_sidebar_interaction_mechanisms_part_2.pdf`, `LUX_right_sidebar_interaction_states_part_3.pdf`.]
    #bron[Het meetdocument van de labs: `The right column, ten ways.md` (lux2-vault).]
    #bron[De 24 code-analyses: `design-review/data/jury.json`; pins en oordelen: `commentaar.json`.]
    #bron[De twee levende labs in lux2 — design-lab en design-lab-choosing — met echte tokens, licht en donker.]
    #bron[De W3C-bronnen die de tegenlezing aanhaalt: WCAG 2.2 Target Size, Contrast en Non-text Contrast; de ARIA-patronen Combobox en Listbox; Pointer Gestures, Dragging Movements en Character Key Shortcuts.]
    #v(1mm)
    #kader(ZAAL + "scherm-4-arena.png", 62mm)
    #bijschrift[De zaalpresentatie, ronde 2: Q Scan speelt groot, de opdracht loopt mee.]
  ])

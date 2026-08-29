#!/bin/sh
# kf-promote.sh — draai ÉÉN kengetallen-combinatie uit tot een branch die naar main kan (issue #150).
#
#   usage:  bash tools/kf-promote.sh <ontwerp>-<plek> [branch]
#           bash tools/kf-promote.sh --list
#
#           <ontwerp>  current | panel | cards | strip
#           <plek>     below | above
#           [branch]   naam van de nieuwe branch; standaard FrontendUIfixes_kengetallen-<ontwerp>-<plek>
#
# WAT HET DOET. De vergelijkings-branch draagt vier ontwerpen × twee plekken plus een schakelaar; main hoort
# er ÉÉN combinatie van te krijgen, zonder schakelaar en zonder de afgevallen ontwerpen. Dit script maakt
# die branch:
#
#   1. het gekozen ontwerp-bestand wordt KeyFigures.svelte           (de component die ResultsPanel aanroept)
#      en zijn `../keyFigures`-import wordt `./keyFigures`           (het klimt een map omhoog)
#   2. de gekozen plek wordt in zijn `homePlace`-default gebakken    (de schakelaar gaf hem eerst door)
#   3. de map kf/ verdwijnt, met de andere ontwerpen erin
#   4. kfVariant.svelte.ts en KfVariantSwitcher.svelte verdwijnen    (registry + schakelaar)
#   5. elke regel in App.svelte met de sentinel KF-VARIANTS #150 verdwijnt
#   6. alles wordt in één commit gezet
#
# WAT HET NIET DOET, en waarom dat klopt: ResultsPanel wordt NIET aangeraakt. De twee aanroepen daar geven
# alleen rijen en een sleuf ('above' / 'below') mee, en de component tekent alleen in de zijne. Daarom is de
# aanroep na promotie letterlijk dezelfde als ervoor, ook voor een combinatie die bóven de grafiek komt te
# staan. Dat is de hele reden dat de sleuf een prop is: het maakt een promotie een verplaatsing van bestanden
# plus één gewijzigde default, in plaats van een herschrijving van de grafiekcomponent.
#
# Exit 0 gelukt · 1 verkeerd gebruik · 2 heeft een mens nodig (vuile working tree, geen git-repo).

set -eu

DESIGNS="current panel cards strip"
PLACES="below above"
OUT_DIR="frontend/src/lib/components/output"
KF_DIR="$OUT_DIR/kf"

die() { echo "kf-promote: $1" >&2; exit "${2:-1}"; }

# De bestandsnaam van een ontwerp: cards -> KfCards.svelte. Geen `${x^}` — dit is sh, geen bash.
file_for() {
    case "$1" in
        current) echo "KfCurrent.svelte" ;;
        panel)   echo "KfPanel.svelte" ;;
        cards)   echo "KfCards.svelte" ;;
        strip)   echo "KfStrip.svelte" ;;
        *)       echo "" ;;
    esac
}

if [ $# -lt 1 ] || [ "$1" = "-h" ] || [ "$1" = "--help" ]; then
    sed -n '2,9p' "$0" | sed 's/^# \{0,1\}//'
    exit 1
fi

if [ "$1" = "--list" ]; then
    echo "kengetallen-varianten (issue #150) — <ontwerp>-<plek>:"
    for d in $DESIGNS; do
        for pl in $PLACES; do echo "  $d-$pl"; done
    done
    echo ""
    echo "bekijk ze eerst naast elkaar:  http://localhost:5175/?kf=<ontwerp>-<plek>   (5173 via npm run dev)"
    exit 0
fi

VARIANT="$1"
# Splitsen op de LAATSTE koppelstreep, net als splitVariant() in kfVariant.svelte.ts.
DESIGN=${VARIANT%-*}
PLACE=${VARIANT##*-}
[ "$DESIGN" != "$VARIANT" ] || die "geef ontwerp EN plek, bijv. 'cards-above'. Zie --list"

SRC=$(file_for "$DESIGN")
[ -n "$SRC" ] || die "onbekend ontwerp '$DESIGN'. Kies uit: $DESIGNS"
case "$PLACE" in
    below|above) ;;
    *) die "onbekende plek '$PLACE'. Kies uit: $PLACES" ;;
esac

BRANCH="${2:-FrontendUIfixes_kengetallen-$VARIANT}"

root=$(git rev-parse --show-toplevel 2>/dev/null) || die "niet in een git-repo" 2
cd "$root" || die "kan niet naar $root" 2

# Een promotie die bovenop ongecommit werk landt is niet terug te draaien met één `git checkout`, dus die
# weigeren we. Liever hier stoppen dan een branch afleveren waarin twee dingen door elkaar zitten.
if [ -n "$(git status --porcelain)" ]; then
    die "de working tree is niet schoon — commit of stash eerst, dan opnieuw" 2
fi

[ -f "$KF_DIR/$SRC" ] || die "$KF_DIR/$SRC bestaat niet — is deze branch al gepromoveerd?" 2

FROM=$(git rev-parse --abbrev-ref HEAD)
git checkout -b "$BRANCH" >/dev/null 2>&1 || die "kon branch '$BRANCH' niet maken (bestaat hij al?)" 2
echo "kf-promote: ontwerp '$DESIGN' op plek '$PLACE' -> branch '$BRANCH' (van '$FROM')"

# 1. het gekozen ontwerp wordt DE component. -f omdat KeyFigures.svelte de wissel is die eroverheen gaat.
git mv -f "$KF_DIR/$SRC" "$OUT_DIR/KeyFigures.svelte"

# 1b. Het bestand klimt een map omhoog (kf/ -> output/), dus zijn ene relatieve import moet mee. Zonder
#     dit stapje wijst `../keyFigures` naar components/keyFigures en faalt svelte-check op de nieuwe
#     branch -- de eerste versie van dit script deed dat, en dat is precies waarom het hier staat.
sed -i "s|from '\.\./keyFigures'|from './keyFigures'|" "$OUT_DIR/KeyFigures.svelte"
if grep -q "from '\.\./keyFigures'" "$OUT_DIR/KeyFigures.svelte"; then
    die "de import naar keyFigures.ts is niet herschreven -- controleer $OUT_DIR/KeyFigures.svelte" 2
fi

# 2. de gekozen plek in de `homePlace`-default bakken. Zonder de schakelaar krijgt de component die prop niet
#    meer door, dus de default IS vanaf nu de plek. Weer met een controle erachter: een sed die niets raakt
#    moet luidruchtig falen, niet stil een blok op de verkeerde plek opleveren.
sed -i "s|homePlace = '[a-z]*'|homePlace = '$PLACE'|" "$OUT_DIR/KeyFigures.svelte"
if ! grep -q "homePlace = '$PLACE'" "$OUT_DIR/KeyFigures.svelte"; then
    die "de homePlace-default is niet op '$PLACE' gezet -- controleer $OUT_DIR/KeyFigures.svelte" 2
fi

# 3 + 4. de rest van de vergelijkings-machinerie. READ-ME-FIRST.md zit in kf/ en gaat mee met die map.
git rm -r -q "$KF_DIR"
git rm -q "frontend/src/lib/kfVariant.svelte.ts"
git rm -q "$OUT_DIR/KfVariantSwitcher.svelte"

# 5. de sentinel-regels uit App.svelte. Alles op één regel, dus één grep volstaat — geen bereik-surgery,
#    en het faalt zichtbaar (regelaantal) in plaats van stil als er iets niet klopt.
APP="frontend/src/lib/App.svelte"
before=$(wc -l < "$APP")
grep -v 'KF-VARIANTS #150' "$APP" > "$APP.tmp" && mv "$APP.tmp" "$APP"
after=$(wc -l < "$APP")
[ "$before" -gt "$after" ] || die "geen enkele KF-VARIANTS-regel gevonden in $APP — controleer met de hand" 2
echo "kf-promote: App.svelte — $((before - after)) sentinel-regels geschrapt"

# 6. de kopregel van de gepromoveerde component vertelt nu een verhaal over een keuze die al gemaakt is.
#    We laten de tekst staan (hij legt het ONTWERP uit, en dat blijft waar) en zetten er één regel boven.
tmp="$OUT_DIR/.kf-promote.tmp"
{
    echo "<!-- Gepromoveerd uit de kengetallen-vergelijking van issue #150: ontwerp \`$DESIGN\`, plek \`$PLACE\`."
    echo "     De andere ontwerpen, de andere plek en de schakelaar staan in branch $FROM, hier niet meer. -->"
    cat "$OUT_DIR/KeyFigures.svelte"
} > "$tmp"
mv "$tmp" "$OUT_DIR/KeyFigures.svelte"

git add -A
git commit -q -m "kengetallen: promoveer '$DESIGN' op '$PLACE' (issue #150)

Eén ontwerp op één plek voor het kengetallen-blok bij de grafieken, uitgedraaid
uit de vergelijkings-branch $FROM. De schakelaar, de variant-registry en de
afgevallen ontwerpen zijn hier verwijderd; ResultsPanel is niet gewijzigd.

Refs #150"

echo ""
echo "kf-promote: klaar."
echo "  branch:   $BRANCH"
echo "  ontwerp:  $DESIGN op $PLACE"
echo "  bestand:  $OUT_DIR/KeyFigures.svelte"
echo ""
echo "  controleer met:   npm run dev        (en dan http://localhost:5173/)"
echo "  daarna:           git push -u origin $BRANCH"

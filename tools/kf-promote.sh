#!/bin/sh
# kf-promote.sh — draai ÉÉN kengetallen-variant uit tot een branch die naar main kan (issue #150).
#
#   usage:  bash tools/kf-promote.sh <variant> [branch]
#           bash tools/kf-promote.sh --list
#
#           <variant>  current | panel | cards | hero | strip
#           [branch]   naam van de nieuwe branch; standaard FrontendUIfixes_kengetallen-<variant>
#
# WAT HET DOET. De vergelijkings-branch draagt vijf ontwerpen plus een schakelaar; main hoort er één te
# krijgen, zonder schakelaar en zonder de vier afgevallen ontwerpen. Dit script maakt die branch:
#
#   1. het gekozen variant-bestand wordt KeyFigures.svelte           (de component die ResultsPanel aanroept)
#      en zijn `../keyFigures`-import wordt `./keyFigures`           (het klimt een map omhoog)
#   2. de map kf/ verdwijnt, met de vier andere ontwerpen erin
#   3. kfVariant.svelte.ts en KfVariantSwitcher.svelte verdwijnen    (registry + schakelaar)
#   4. elke regel in App.svelte met de sentinel KF-VARIANTS #150 verdwijnt
#   5. alles wordt in één commit gezet
#
# WAT HET NIET DOET, en waarom dat klopt: ResultsPanel wordt NIET aangeraakt. De twee aanroepen daar geven
# alleen rijen en een sleuf ('above' / 'below') mee, en elke variant beslist zelf in welke sleuf hij tekent.
# Daarom is de aanroep na promotie letterlijk dezelfde als ervoor, ook voor de variant die verhuist (strip).
# Dat is de hele reden dat de sleuf een prop is: het maakt een promotie een verplaatsing van bestanden in
# plaats van een herschrijving van de grafiekcomponent.
#
# Exit 0 gelukt · 1 verkeerd gebruik · 2 heeft een mens nodig (vuile working tree, geen git-repo).

set -eu

VARIANTS="current panel cards hero strip"
OUT_DIR="frontend/src/lib/components/output"
KF_DIR="$OUT_DIR/kf"

die() { echo "kf-promote: $1" >&2; exit "${2:-1}"; }

# De bestandsnaam van een variant: cards -> KfCards.svelte. Geen `${x^}` — dit is sh, geen bash.
file_for() {
    case "$1" in
        current) echo "KfCurrent.svelte" ;;
        panel)   echo "KfPanel.svelte" ;;
        cards)   echo "KfCards.svelte" ;;
        hero)    echo "KfHero.svelte" ;;
        strip)   echo "KfStrip.svelte" ;;
        *)       echo "" ;;
    esac
}

if [ $# -lt 1 ] || [ "$1" = "-h" ] || [ "$1" = "--help" ]; then
    sed -n '2,12p' "$0" | sed 's/^# \{0,1\}//'
    exit 1
fi

if [ "$1" = "--list" ]; then
    echo "kengetallen-varianten (issue #150):"
    for v in $VARIANTS; do echo "  $v"; done
    echo ""
    echo "bekijk ze eerst naast elkaar:  http://localhost:5175/?kf=<variant>   (5173 als je met npm run dev start)"
    exit 0
fi

VARIANT="$1"
SRC=$(file_for "$VARIANT")
[ -n "$SRC" ] || die "onbekende variant '$VARIANT'. Kies uit: $VARIANTS"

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
echo "kf-promote: '$VARIANT' -> branch '$BRANCH' (van '$FROM')"

# 1. het gekozen ontwerp wordt DE component. -f omdat KeyFigures.svelte de wissel is die eroverheen gaat.
git mv -f "$KF_DIR/$SRC" "$OUT_DIR/KeyFigures.svelte"

# 1b. Het bestand klimt een map omhoog (kf/ -> output/), dus zijn ene relatieve import moet mee. Zonder
#     dit stapje wijst `../keyFigures` naar components/keyFigures en faalt svelte-check op de nieuwe
#     branch -- de eerste versie van dit script deed dat, en dat is precies waarom het hier staat.
sed -i "s|from '\.\./keyFigures'|from './keyFigures'|" "$OUT_DIR/KeyFigures.svelte"
if grep -q "from '\.\./keyFigures'" "$OUT_DIR/KeyFigures.svelte"; then
    die "de import naar keyFigures.ts is niet herschreven -- controleer $OUT_DIR/KeyFigures.svelte" 2
fi

# 2 + 3. de rest van de vergelijkings-machinerie. READ-ME-FIRST.md zit in kf/ en gaat mee met die map.
git rm -r -q "$KF_DIR"
git rm -q "frontend/src/lib/kfVariant.svelte.ts"
git rm -q "$OUT_DIR/KfVariantSwitcher.svelte"

# 4. de sentinel-regels uit App.svelte. Alles op één regel, dus één grep volstaat — geen bereik-surgery,
#    en het faalt zichtbaar (regelaantal) in plaats van stil als er iets niet klopt.
APP="frontend/src/lib/App.svelte"
before=$(wc -l < "$APP")
grep -v 'KF-VARIANTS #150' "$APP" > "$APP.tmp" && mv "$APP.tmp" "$APP"
after=$(wc -l < "$APP")
[ "$before" -gt "$after" ] || die "geen enkele KF-VARIANTS-regel gevonden in $APP — controleer met de hand" 2
echo "kf-promote: App.svelte — $((before - after)) sentinel-regels geschrapt"

# 5. de kopregel van de gepromoveerde component vertelt nu een verhaal over een keuze die al gemaakt is.
#    We laten de tekst staan (hij legt het ONTWERP uit, en dat blijft waar) en zetten er één regel boven.
tmp="$OUT_DIR/.kf-promote.tmp"
{
    echo "<!-- Gepromoveerd uit de kengetallen-vergelijking van issue #150: dit was variant \`$VARIANT\`."
    echo "     De vier andere ontwerpen en de schakelaar staan in branch $FROM en zijn hier verwijderd. -->"
    cat "$OUT_DIR/KeyFigures.svelte"
} > "$tmp"
mv "$tmp" "$OUT_DIR/KeyFigures.svelte"

git add -A
git commit -q -m "kengetallen: promoveer variant '$VARIANT' (issue #150)

Eén ontwerp voor het kengetallen-blok onder de grafieken, uitgedraaid uit de
vergelijkings-branch $FROM. De schakelaar, de variant-registry en de vier
afgevallen ontwerpen zijn hier verwijderd; ResultsPanel is niet gewijzigd.

Refs #150"

echo ""
echo "kf-promote: klaar."
echo "  branch:   $BRANCH"
echo "  bestand:  $OUT_DIR/KeyFigures.svelte"
echo ""
echo "  controleer met:   npm run dev        (en dan http://localhost:5173/)"
echo "  daarna:           git push -u origin $BRANCH"

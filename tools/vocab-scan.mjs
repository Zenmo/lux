// vocab-scan.mjs - checks that a note keeps to a small fixed set of names.
//
// Why it exists: a note written for a non-programmer is only readable if every name for a part of
// the system is defined before use and never swapped for a near-synonym. Promising that is cheap;
// measuring it is not. This flags every banned word with its line number, so the claim
// "no undefined term appears in this note" can be re-derived instead of retyped.
//
// Usage:  node tools/vocab-scan.mjs "<file>" <en|nl>
// Exit:   prints one line per hit, then CLEAN or a count. Hits inside code, quotes, wikilinked
//         note titles, file paths, and the appendix (for appendix-only words) are not reported.
//
// Reviewing a hit is part of the job: a word being NAMED as retired is a legitimate hit.
// Written 28 Jul 2026 for [[Which side decides what the screen looks like]].
import fs from 'node:fs'
const [, , file, lang = 'en'] = process.argv
const raw = fs.readFileSync(file, 'utf8')

// Lines that are allowed to contain anything: fenced code, inline code, direct quotes,
// file paths, and the two blocks that exist precisely to name the banned words.
const EXEMPT = /^(> |\| `|.*\bbackend\/|.*\bfrontend\/src\b)/

const BANNED = {
  en: {
    'API': 'means three things; say "the message" or name the part',
    'backend': 'say "the Java program"',
    'frontend': 'say "the browser app"',
    'client': 'not a defined name here',
    'server': 'ambiguous; say "the Java program" or "the listener"',
    'middleware': 'undefined',
    'endpoint': 'undefined; say "message"',
    'payload': 'undefined; say "message"',
    'request': 'undefined; say "message"',
    'response': 'undefined; say "message"',
    'port': 'undefined',
    'deploy': 'say "install"',
    'deployed': 'say "installed"',
    'render': 'say "draw"',
    'instance': 'undefined',
    'class': 'say "file"',
    'object': 'undefined',
    'function': 'say "instruction"',
    'method': 'say "instruction"',
    'task': 'say "instruction"',
    'job': 'say "instruction"',
    'action': 'say "instruction"',
    'widget': 'say "control"',
    'component': 'undefined',
    'module': 'undefined',
    'library': 'undefined',
    'framework': 'undefined',
    'domain': 'say "the old AnyLogic app"',
    'scope': 'only inside a quote',
    'layer': 'only "the service layer", and only in the appendix',
    'interface': 'ambiguous',
    'contract': 'say "message"',
    'serialize': 'undefined',
    'type': 'undefined',
    'typed': 'undefined',
    'untyped': 'undefined',
    'DTO': 'undefined',
    'stack': 'undefined',
    'separation of concerns': 'explain instead of naming',
  },
  nl: {
    'API': 'betekent drie dingen; zeg "het bericht" of noem het onderdeel',
    'backend': 'zeg "het Java-programma"',
    'frontend': 'zeg "de browser-app"',
    'client': 'geen gedefinieerde naam',
    'server': 'dubbelzinnig',
    'middleware': 'niet gedefinieerd',
    'endpoint': 'zeg "bericht"',
    'payload': 'zeg "bericht"',
    'request': 'zeg "bericht"',
    'response': 'zeg "bericht"',
    'poort': 'niet nodig',
    'netwerkpoort': 'niet nodig',
    'uitrollen': 'zeg "installeren"',
    'uitgerold': 'zeg "geïnstalleerd"',
    'renderen': 'zeg "tekenen"',
    'instantie': 'niet gedefinieerd',
    'klasse': 'zeg "bestand"',
    'object': 'niet gedefinieerd',
    'functie': 'zeg "opdracht"',
    'methode': 'zeg "opdracht"',
    'klus': 'zeg "opdracht"',
    'taak': 'zeg "opdracht"',
    'handeling': 'zeg "opdracht"',
    'ding': 'te vaag; noem het',
    'widget': 'zeg "knop"',
    'component': 'niet gedefinieerd',
    'module': 'niet gedefinieerd',
    'bibliotheek': 'niet gedefinieerd',
    'domein': 'zeg "de oude AnyLogic-app"',
    'scope': 'alleen binnen een citaat',
    'laag': 'alleen "service-laag", alleen in de bijlage',
    'interface': 'dubbelzinnig',
    'contract': 'zeg "bericht"',
    'getypeerd': 'niet gedefinieerd',
    'ongetypeerd': 'niet gedefinieerd',
    'waardetype': 'omschrijf het',
    'versiebeheer': 'omschrijf het',
    'kant': 'zeg "het Java-programma" of "de browser-app"',
  },
}

const list = BANNED[lang]
const lines = raw.split('\n')
const ALLOWED_PHRASES = ['service layer', 'service-laag', 'Service layer', 'Service-laag']
let hits = 0
let inAppendix = false
const APPENDIX_ONLY = new Set()
lines.forEach((line, i) => {
  if (/^## .*(Appendix|Bijlage)/i.test(line)) inAppendix = true
  if (EXEMPT.test(line)) return
  const stripped = ALLOWED_PHRASES.reduce((a,p)=>a.split(p).join(''), line).replace(/`[^`]*`/g, '').replace(/\*"[^"]*"\*/g, '')
  for (const [word, why] of Object.entries(list)) {
    const re = new RegExp('(^|[^\\p{L}-])' + word.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '(?=[^\\p{L}-]|$)', 'giu')
    if (inAppendix && APPENDIX_ONLY.has(word)) continue
    const found = stripped.match(re)
    if (found) { console.log(`L${i + 1}  ${word.padEnd(22)} x${found.length}  -> ${why}`); hits += found.length }
  }
})
console.log(hits === 0 ? '\nCLEAN - no banned word outside code, quotes or the vocabulary block' : `\n${hits} hit(s) to review`)

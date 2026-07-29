import os, re, collections

root = "backend/merged/src/main/java/energy/lux"
decl = re.compile(r'^\s*private\s+(?:static\s+)?(?:final\s+)?[\w<>\[\],.\s?]+?\s+(\w+)\s*[(=;]', re.M)
comment = re.compile(r'//[^\n]*|/\*.*?\*/', re.S)
strlit = re.compile(r'"(?:[^"\\]|\\.)*"')

reflect_files = set()
cand = collections.Counter()
tot = 0

for dp, _, fs in os.walk(root):
    for f in fs:
        if not f.endswith(".java"):
            continue
        p = os.path.join(dp, f)
        src = open(p, encoding="utf-8", errors="replace").read()
        if "java.lang.reflect" in src:
            reflect_files.add(f)
        body = strlit.sub(" ", comment.sub(" ", src))
        for m in decl.finditer(src):
            name = m.group(1)
            tot += 1
            if len(re.findall(r'\b' + re.escape(name) + r'\b', body)) <= 1:
                cand[f] += 1

print("private members declared      :", tot)
print("with NO other mention in file :", sum(cand.values()), "across", len(cand), "files")
print()
print("files using reflection (Jackson walks these):", len(reflect_files))
for f in sorted(reflect_files):
    print("   ", f)
print()
print("unused-looking private members INSIDE a reflection file:",
      sum(c for f, c in cand.items() if f in reflect_files))
print()
print("top files:")
for f, c in cand.most_common(10):
    print("  %3d  %s%s" % (c, f, "   <-- REFLECTION FILE" if f in reflect_files else ""))

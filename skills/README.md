This directory contains agent skills.

You can symlink or copy skills for your specific agent framework.

Claude Code:

```
install --directory .claude/skills
ln -s ../../skills/java-format .claude/skills/java-format
```

OpenCode:

```
install --directory .opencode/skills
ln -s ../../skills/java-format .opencode/skills/java-format
```


Junie:

```
install --directory .junie/skills
ln -s ../../skills/java-format .junie/skills/java-format
```

Windows PowerShell equivalents:

```
New-Item -ItemType Junction -Path .claude\skills\java-format -Target ..\..\skills\java-format
New-Item -ItemType Junction -Path .opencode\skills\java-format -Target ..\..\skills\java-format
New-Item -ItemType Junction -Path .junie\skills\java-format -Target ..\..\skills\java-format
```

# MCmod_QuadaAdvancedText

Text effects for Minecraft 26.4.1, from one Fabric client mod and one Paper plugin.
It adds animated text (wave, shake, glitch and more), a scale that changes the real text width, outlines, glow and gradients.
This mod was written with an AI coding tool (Claude Code) and is checked by the maintainer in real use.

## At a glance

| | 26.4.1 (`main`) |
|---|---|
| Version | `0.1.6` |
| Client mod | Minecraft 26.4.1, Fabric, client only, Fabric Loader 0.20.1+ (no Fabric API needed) |
| Server plugin | Paper 26.4.1, no dependencies. Optional, because `/tellraw` works right away. |
| Works with | Iris (effects stay visible with shaders on), Mod Menu (settings screen) |
| Settings | `config/quada_advanced_text.json`, or Mod Menu → QuadaAdvancedText |
| Java | 25 |

Downloads are on the [Releases](https://github.com/kwangsoo-assemble/MCmod_QuadaAdvancedText/releases) page.

```
/tellraw @s {text:"Wave",insertion:"qat:effect=wave a=2;scale=2"}
```

## What it does

- Effects ride in the vanilla `insertion` field as a spec that starts with `qat:`.
- Text without a `qat:` insertion is drawn exactly as vanilla, and players without the mod see plain text.
- 15 formula effects and 7 code effects, including `typewriter` and `scramble` reveals.
- Resource packs can add effects or override them with formulas.
- Shadows and outlines (`outline`, `glow`, `sign_glow` and more) that hug fine-pixel fonts.
- Dyes: `rainbow`, `gradient`, `metal` and `pulse`.
- `scale` and `offset` change the real text width and the height.
- Text sprites have no shadow by default, and packs can draw them at their own size.
- The Paper plugin adds MiniMessage tags such as `<effect:wave>`.

## More

The [wiki](https://github.com/kwangsoo-assemble/MCmod_QuadaAdvancedText/wiki) has the details.

- [Spec syntax](https://github.com/kwangsoo-assemble/MCmod_QuadaAdvancedText/wiki/Spec-Syntax): how a `qat:` spec is written
- [Effects](https://github.com/kwangsoo-assemble/MCmod_QuadaAdvancedText/wiki/Effects): formula and code effects, and reveals
- [Custom effects](https://github.com/kwangsoo-assemble/MCmod_QuadaAdvancedText/wiki/Custom-Effects): adding effects with a resource pack
- [Shadows](https://github.com/kwangsoo-assemble/MCmod_QuadaAdvancedText/wiki/Shadows): shadows, outlines, glow and text sprites
- [Dyes](https://github.com/kwangsoo-assemble/MCmod_QuadaAdvancedText/wiki/Dyes)
- [Settings](https://github.com/kwangsoo-assemble/MCmod_QuadaAdvancedText/wiki/Settings)
- [Server plugin](https://github.com/kwangsoo-assemble/MCmod_QuadaAdvancedText/wiki/Server-Plugin): MiniMessage tags and the Java API
- [Building](https://github.com/kwangsoo-assemble/MCmod_QuadaAdvancedText/wiki/Building)
- [History](https://github.com/kwangsoo-assemble/MCmod_QuadaAdvancedText/wiki/History)

## License

MPL-2.0 (`LICENSE`).
The effect looks and default values are ported from the text effects of our own 1.21.8 core resource pack shaders.
A few effects borrow only ideas from the documentation of other text effect mods, and all code is new.

# Film Lab color tables

The six RGB tables in this directory are adapted from the RawTherapee Film
Simulation Collection, version 2015-09-20, credited to Pat David, Pavlov
Dmitry, and Michael Ezra in the upstream notice.

- License for these tables and their adaptations: [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
- [Upstream collection and attribution](https://rawpedia.pixls.us/film_simulation/) · [upstream notice](https://github.com/cedeber/hald-clut/blob/master/HaldCLUT/Film%20Simulation/README.txt).
- Adaptations: sampled onto a 17×17×17 sRGB grid (R fastest), stored as packed RGB8, trilinear interpolation at runtime. FL-04 blends the source table 86% with the identity grid.
- Raya adds editable exposure, white balance, grain, glow and vignette outside the tables. No VSCO or Dazz Cam assets. Film names describe independent emulations, not endorsements.

| Code | Upstream table | SHA-256 of adapted table |
|---|---|---|
| FL-01 | [Kodak Portra 400 2.png](https://raw.githubusercontent.com/cedeber/hald-clut/3b3180f82d4dcea1e6e8c5648473539a910d7f49/HaldCLUT/Film%20Simulation/Color/Kodak/Kodak%20Portra%20400%202.png) | `bf39dca9fffb798a88ffa9139f4adedb4523ed37aabd667cec3ecc045cf64a04` |
| FL-02 | [Fuji Superia 400 2.png](https://raw.githubusercontent.com/cedeber/hald-clut/3b3180f82d4dcea1e6e8c5648473539a910d7f49/HaldCLUT/Film%20Simulation/Color/Fuji/Fuji%20Superia%20400%202.png) | `35acbcbd3b08f212e743fb43d20b6b149491d46e14ef389171825fb5f943b6a2` |
| FL-03 | [Fuji Velvia 50.png](https://raw.githubusercontent.com/cedeber/hald-clut/3b3180f82d4dcea1e6e8c5648473539a910d7f49/HaldCLUT/Film%20Simulation/Color/Fuji/Fuji%20Velvia%2050.png) | `9dadedf491c1ae279a93bc25f474fa79e5a2918a9a412e71fd759b3c72e4d055` |
| FL-04 | [Polaroid PX-70 3.png](https://raw.githubusercontent.com/cedeber/hald-clut/3b3180f82d4dcea1e6e8c5648473539a910d7f49/HaldCLUT/Film%20Simulation/Color/Polaroid/Polaroid%20PX-70%203.png) | `581d0ef983045d3e68ad75203c655d60cd24814ca4c988890eddc717af0028de` |
| FL-05 | [Fuji Superia X-Tra 800.png](https://raw.githubusercontent.com/cedeber/hald-clut/3b3180f82d4dcea1e6e8c5648473539a910d7f49/HaldCLUT/Film%20Simulation/Color/Fuji/Fuji%20Superia%20X-Tra%20800.png) | `458e92684b2ef19686f1f7d1fc4583f263806d1378800142e21ef943a08f94bf` |
| FL-06 | [FoggyNight.png](https://raw.githubusercontent.com/cedeber/hald-clut/3b3180f82d4dcea1e6e8c5648473539a910d7f49/HaldCLUT/Film%20Simulation/Color/CreativePack-1/FoggyNight.png) | `3acfb29a4920bc3fba26217bf0f11ed6acf44672c40f40cb222f6b322568bd77` |

const r = String.raw;
const P1516 = r`Two volatile liquids A and B form an ideal solution. Consider a 5 molal solution of B in A inside a closed container having a total vapour pressure of 100 mm Hg at 300 K. The vapour pressure of pure A at 300 K is 105 mm Hg. Assume that A and B behave as ideal gases in the vapour phase.

Given:
The gas constant $R=0.08\ \text{L atm K}^{-1}\text{mol}^{-1}$
Molar mass of A is $50\ \text{g mol}^{-1}$
Molar mass of B is $57\ \text{g mol}^{-1}$
Density of liquid B at 300 K is $0.5$ g/mL
$1\ \text{atm}=760$ mm Hg`;
const P1718 = r`Consider the following reaction sequence in which **J**, **K**, **L** and **M** are the major products.

m-Xylene is treated with (1) $\ce{ClCOCH2Cl}$, anhydrous $\ce{AlCl3}$; (2) $\ce{NaI}$, heat; (3) sodium 3-nitrophenoxide, to give **J**. **J** is treated with (1) $\ce{NaBH4}$; (2) $\ce{PBr3}$ to give **K** (molar mass: 350 g/mol). **K** with excess $\ce{NH3}$ gives **L** (nitrogen containing compound); **K** with $\ce{PhSNa}$ gives **M** (sulphur containing compound).

Given: Atomic mass (in amu): H : 1, C : 12, N : 14, O : 16, S : 32, Br : 80, Ba : 137`;
const M1718 = [["adv-2026-p2-che-17/scheme.png", "Reaction scheme as printed: m-xylene; reagents 1. chloroacetyl chloride, anhydrous AlCl3; 2. NaI, heat; 3. sodium 3-nitrophenoxide; gives J. J with 1. NaBH4; 2. PBr3 gives K (molar mass 350 g/mol). K with excess NH3 gives L (nitrogen containing compound); K with PhSNa gives M (sulphur containing compound)."]];
const sugarOpts = ["Structure (A) in the figure", "Structure (B) in the figure", "Structure (C) in the figure", "Structure (D) in the figure"];
export default [
{ n: 1, pg: 21, ch: "electrochemistry", tp: "kohlrausch-law", d: "medium",
  dr: r`Extrapolate each salt to infinite dilution with $\Lambda=\Lambda^\circ-A\sqrt c$ before combining by Kohlrausch's law.`,
  stem: r`At 300 K, the molar conductivities of the aqueous solutions of three salts at two different concentrations are given below:

| Salt | Concentration (M) | Molar conductivity ($\text{S cm}^2\text{mol}^{-1}$) |
|---|---|---|
| $\ce{NaNO3}$ | 0.01 | 111 |
| $\ce{NaNO3}$ | 0.04 | 101 |
| $\ce{NaCl}$ | 0.01 | 117 |
| $\ce{NaCl}$ | 0.04 | 107 |
| $\ce{AgNO3}$ | 0.01 | 125 |
| $\ce{AgNO3}$ | 0.04 | 116 |

The conductivity of a saturated aqueous solution of AgCl is $1.40\times10^{-6}\ \text{S cm}^{-1}$ at 300 K. If the solubility of AgCl in water at 300 K is $X\ \text{mol L}^{-1}$, then $\log_{10}(X^{-1})$ is

(Assume that AgCl dissolved in water ionizes completely and that the molar conductivity of saturated AgCl solution is equal to its limiting molar conductivity.)`,
  opts: ["3", "4", "5", "6"], key: "C",
  sol: r`For strong electrolytes $\Lambda=\Lambda^\circ-A\sqrt c$; $\sqrt c$ is $0.1$ and $0.2$, so $\Lambda^\circ=2\Lambda(0.01)-\Lambda(0.04)$:
$\ce{NaNO3}$: $121$; $\ce{NaCl}$: $127$; $\ce{AgNO3}$: $134\ \text{S cm}^2\text{mol}^{-1}$.

$\Lambda^\circ(\ce{AgCl})=134+127-121=140\ \text{S cm}^2\text{mol}^{-1}$.

$X=\dfrac{\kappa}{\Lambda^\circ}=\dfrac{1.40\times10^{-6}}{140}=10^{-8}\ \text{mol cm}^{-3}=10^{-5}\ \text{mol L}^{-1}$, so $\log_{10}(X^{-1})=5$. The answer is (C).` },
{ n: 2, pg: 21, ch: "chemical-bonding", tp: "vsepr-theory", d: "easy",
  dr: r`Standard VSEPR comparison: lone pair versus single electron versus none.`,
  stem: r`The correct order of ONO bond angle in the given species is`,
  opts: [r`$\ce{NO2+ < NO2 < NO3- < NO2-}$`, r`$\ce{NO2- < NO3- < NO2 < NO2+}$`, r`$\ce{NO3- < NO2- < NO2 < NO2+}$`, r`$\ce{NO2- < NO3- < NO2+ < NO2}$`], key: "B",
  sol: r`$\ce{NO2+}$ is linear ($180^\circ$). $\ce{NO3-}$ is trigonal planar ($120^\circ$). $\ce{NO2}$ has one unpaired electron on N, which repels less than a lone pair, so the angle opens to about $134^\circ$. $\ce{NO2-}$ has a full lone pair on N, about $115^\circ$.

$\ce{NO2- < NO3- < NO2 < NO2+}$. The answer is (B).` },
{ n: 3, pg: 22, ch: "aldehydes-ketones-carboxylic-acids", tp: "aldol-and-cannizzaro", d: "medium",
  dr: r`Ozonolysis of polyisoprene to 4-oxopentanal, then an intramolecular aldol into a five-membered ring.`,
  stem: r`Natural rubber on complete ozonolysis ($\ce{O3}$/Zn-$\ce{H2O}$) gives compound **X** as the major product. **X** gives positive iodoform and Tollen's tests. **X** on heating with aqueous NaOH gives **Y** as the major product. **Y** is`,
  media: [["adv-2026-p2-che-03/options.png", "Four structures. A: cyclopent-2-en-1-one. B: a cyclopropane bearing OH on one carbon and an acetyl group on the adjacent carbon. C: a cyclohexa-1,4-diene bearing acetyl groups at C1 and C4. D: a bicyclic compound, a seven-membered ring with a C=C and a ketone fused to a five-membered cyclic hemiacetal (ring O, OH on the carbon next to it) with a methyl at the ring junction."]],
  opts: sugarOpts, key: "A",
  sol: r`Natural rubber is cis-1,4-polyisoprene, $\ce{-[CH2-C(CH3)=CH-CH2]_n-}$. Cleaving every $\ce{C=C}$ gives $\ce{CH3COCH2CH2CHO}$ (4-oxopentanal), **X**: a methyl ketone (iodoform) and an aldehyde (Tollens').

With aqueous NaOH the enolate of the methyl group attacks the aldehyde intramolecularly, forming a five-membered ring (3-hydroxycyclopentanone), which dehydrates on heating to cyclopent-2-en-1-one, **Y**. The answer is (A).` },
{ n: 4, pg: 23, ch: "biomolecules", tp: "carbohydrates", d: "hard",
  dr: r`Four close drawings differ in C4 configuration and in which fructose carbon carries the glycosidic oxygen; both must be read from chair and Haworth forms.`,
  stem: r`A known artificial sweetener **X** is composed of 4-chloro-4-deoxy-$\alpha$-D-galactose and 1,6-dichloro-1,6-dideoxy-$\beta$-D-fructose joined by a glycosidic linkage. Structure of D-galactose is given below:

The correct structure of **X** is`,
  media: [["adv-2026-p2-che-04/galactose.png", "Fischer projection of D-galactose: CHO at top; OH on the right at C2, left at C3, left at C4, right at C5; CH2OH at the bottom."], ["adv-2026-p2-che-04/options.png", "Four disaccharide structures, each a chair pyranose joined through an oxygen to a furanose carrying two CH2Cl groups. A: Cl axial at C4 of the pyranose, axial alpha link at C1, oxygen bonded directly to the fructose anomeric carbon that bears CH2Cl. B: as A but Cl equatorial at C4 (glucose configuration). C: Cl equatorial at C4 and the link oxygen joined to the fructose through an extra CH2. D: Cl axial at C4 but the link oxygen joined to the fructose through an extra CH2."]],
  opts: sugarOpts, key: "A",
  sol: r`**X** is sucralose: the anomeric C1 of the galactose unit is joined through one oxygen directly to the anomeric C2 of the fructose unit (a 1,2-glycosidic link, as in sucrose).

Galactose differs from glucose at C4, where the OH is axial in the $^4C_1$ chair; in 4-chloro-4-deoxy-galactose the Cl takes that axial position. The $\alpha$ link puts the C1 oxygen axial.

In the fructofuranose part, C1 and C6 both carry Cl ($\ce{CH2Cl}$ on C2 and on C5), and the glycosidic oxygen sits on C2 itself.

(B) has Cl equatorial at C4 (a glucose configuration). (C) and (D) join the oxygen to the fructose through an extra $\ce{CH2}$, i.e. not at the anomeric carbon. Only (A) fits. The answer is (A).` },
{ n: 5, pg: 25, ch: "chemical-kinetics", tp: "integrated-rate-laws", d: "easy",
  dr: r`Sketch $[\mathrm P]$, $d[\mathrm R]/dt$, $d[\mathrm P]/dt$ and $k$ from the first-order law and check signs and curvature.`,
  stem: r`For a first-order reaction $\ce{R -> P}$ at a given temperature, $k$ is the rate constant. For this reaction, at the given temperature, the concentrations of **R** and **P** at a time $t$ are $[\mathbf R]$ and $[\mathbf P]$, respectively. The correct graphical representation(s) for this reaction is(are)`,
  media: [["adv-2026-p2-che-05/options.png", "Four graphs. A: [P] against t, starting at zero and rising ever more steeply (concave up). B: d[R]/dt against [R], a straight line through the origin with positive slope. C: d[P]/dt against t, starting high and decaying towards zero. D: k against t, a horizontal line."]],
  opts: [r`$[\mathbf P]$ against $t$ as in graph (A)`, r`$\dfrac{d[\mathbf R]}{dt}$ against $[\mathbf R]$ as in graph (B)`, r`$\dfrac{d[\mathbf P]}{dt}$ against $t$ as in graph (C)`, r`$k$ against $t$ as in graph (D)`], key: "CD",
  sol: r`$[\mathrm R]=[\mathrm R]_0e^{-kt}$ and $[\mathrm P]=[\mathrm R]_0(1-e^{-kt})$.

(A) $[\mathrm P]$ rises but levels off (concave down), not upward-curving. False.
(B) $\dfrac{d[\mathrm R]}{dt}=-k[\mathrm R]$ is negative, a line of negative slope. False.
(C) $\dfrac{d[\mathrm P]}{dt}=k[\mathrm R]_0e^{-kt}$ decays exponentially. True.
(D) $k$ is constant at a fixed temperature. True.

The answer is (C), (D).`,
  orig: r`Options (A) to (D) are graphs only.` },
{ n: 6, pg: 25, ch: "p-block-elements", tp: "xenon-compounds", d: "easy",
  dr: r`Recall of xenon fluoride preparations and VSEPR shapes.`,
  stem: r`Correct statement(s) about the compounds **P**, **Q** and **R** is(are)

$$\ce{Xe(g) + F2(g) ->[873\ K,\ 7\ bar] P}\qquad(1:5\ \text{ratio})$$
$$\ce{P + O2F2 ->[143\ K] Q + O2}$$
$$\ce{Q + H2O ->[\text{complete hydrolysis}] R + HF}$$`,
  opts: [r`**P** has two lone pairs of electrons on the central atom.`, r`**Q** has a perfect octahedral geometry.`, r`**Q** can act as a fluorinating agent.`, r`The molecular structure of **R** is trigonal pyramidal.`], key: "ACD",
  sol: r`$\ce{Xe + 2F2 -> XeF4}$ (**P**) at 873 K, 7 bar. $\ce{XeF4 + O2F2 -> XeF6 + O2}$ (**Q**) at 143 K. $\ce{XeF6 + 3H2O -> XeO3 + 6HF}$ (**R** $=\ce{XeO3}$).

(A) $\ce{XeF4}$: 4 bond pairs and 2 lone pairs on Xe. True.
(B) $\ce{XeF6}$ has a lone pair as well as six bonds: distorted octahedral. False.
(C) $\ce{XeF6}$ is a strong fluorinating agent. True.
(D) $\ce{XeO3}$: three bonds and one lone pair, trigonal pyramidal. True.

The answer is (A), (C), (D).` },
{ n: 7, pg: 26, ch: "classification-of-elements", tp: "periodic-trends", d: "medium",
  dr: r`Statement (A) needs the configurations of $\mathrm{B^+}$ and $\mathrm{C^+}$, not the usual first-ionisation trend.`,
  stem: r`The correct statement(s) regarding the periodic properties of elements is(are)`,
  opts: [r`Second ionization enthalpy of carbon atom is less than that of boron atom.`, r`Increasing order of ionic radii: $\ce{Al^3+ < Mg^2+ < Na+}$`, r`Under identical conditions, in solid state, the density of potassium metal is more than density of sodium metal.`, r`The H–H bond is weaker than F–F bond.`], key: "AB",
  sol: r`(A) $\ce{B+}$ is $1s^22s^2$: the second electron comes from a filled $2s$ subshell. $\ce{C+}$ is $1s^22s^22p^1$: a single $2p$ electron is easier to remove. So $\Delta_iH_2(\ce{C})<\Delta_iH_2(\ce{B})$. True.
(B) Isoelectronic ions shrink with nuclear charge: $\ce{Al^3+ < Mg^2+ < Na+}$. True.
(C) Potassium ($0.86\ \text{g cm}^{-3}$) is less dense than sodium ($0.97\ \text{g cm}^{-3}$). False.
(D) H–H (about $436\ \text{kJ mol}^{-1}$) is much stronger than F–F (about $158\ \text{kJ mol}^{-1}$). False.

The answer is (A), (B).` },
{ n: 8, pg: 26, ch: "amines", tp: "diazonium-salts", d: "medium",
  dr: r`Two sequences (protected nitration and diazotisation; cumene process and Kolbe) meet in an azo coupling.`,
  stem: r`In the following reaction sequence, **P**, **Q**, **S** and **T** are the major products.

Aniline is treated with (1) $\ce{(CH3CO)2O}$, pyridine; (2) conc. $\ce{HNO3}$, conc. $\ce{H2SO4}$, 288 K, to give **P**. **P** with (1) $\ce{H3O+}$; (2) $\ce{NaNO2}$/HCl, 273–278 K gives **Q**. Cumene is treated with (1) $\ce{O2}/\ce{H3O+}$; (2) $\ce{NaOH}/\ce{CO2}$; (3) $\ce{H3O+}$ to give **S**. **Q** with **S** in aqueous NaOH gives **T**.

The correct statement(s) about **P**, **Q**, **S** and **T** is(are)`,
  media: [["adv-2026-p2-che-08/scheme.png", "Reaction scheme as printed: aniline with 1. acetic anhydride, pyridine; 2. conc. HNO3, conc. H2SO4, 288 K gives P; P with 1. H3O+; 2. NaNO2/HCl, 273-278 K gives Q. Cumene with 1. O2/H3O+; 2. NaOH/CO2; 3. H3O+ gives S; S with Q in aqueous NaOH gives T."]],
  opts: [r`**Q** on treatment with ethanol generates an aromatic aldehyde.`, r`**S** gives positive phthalein dye test.`, r`**P** is a dinitro compound.`, r`**T** is a coloured compound.`], key: "BD",
  sol: r`Acetylation then nitration gives 4-nitroacetanilide (**P**, one nitro group). Hydrolysis gives 4-nitroaniline; diazotisation gives 4-nitrobenzenediazonium chloride (**Q**).

Cumene with $\ce{O2}$ then acid gives phenol (and acetone); Kolbe reaction with $\ce{NaOH/CO2}$ and acidification gives salicylic acid (**S**). **Q** couples with salicylate in alkali para to the OH, giving an azo dye (**T**).

(A) Ethanol reduces the diazonium group to H, giving nitrobenzene, not an aldehyde. False.
(B) **S** is a phenol with a free para position, so it condenses with phthalic anhydride: positive phthalein test. True.
(C) **P** is mononitro. False.
(D) **T** is an azo compound, coloured. True.

The answer is (B), (D).`,
  orig: r`The reaction sequence is printed as a scheme; it is written out in words in the stem.` },
{ n: 9, pg: 26, ch: "biomolecules", tp: "carbohydrates", d: "medium",
  dr: r`Needs the rotations of the D-sugars from the given L values and the Lobry de Bruyn–van Ekenstein rearrangement.`,
  stem: r`The correct statement(s) regarding sugars is(are)

**Given:** Specific rotations of L-($-$)-glucose and L-($+$)-fructose are $-52.5^\circ$ and $+92.5^\circ$, respectively.`,
  opts: [r`On treatment with $\ce{HNO3}$, gluconic acid is oxidized to saccharic acid, whereas glucose is not oxidized to saccharic acid.`, r`Fructose gives a positive Fehling's test because it isomerises to glucose and another aldohexose in the presence of Fehling's reagent.`, r`Invert sugar is an equimolar mixture of D-glucose and D-fructose formed after hydrolysis of the corresponding disaccharide.`, r`Specific rotation of invert sugar is $-40^\circ$.`], key: "BC",
  sol: r`(A) Nitric acid oxidises glucose itself to saccharic (glucaric) acid. False.
(B) In alkali fructose enolises (Lobry de Bruyn–van Ekenstein) to glucose and mannose, aldohexoses that reduce Fehling's solution. True.
(C) Hydrolysis of sucrose gives equal amounts of D-glucose and D-fructose. True.
(D) The D-sugars are the enantiomers of the given L-sugars: $+52.5^\circ$ and $-92.5^\circ$. The equimolar mixture has $\frac{52.5-92.5}{2}=-20^\circ$, not $-40^\circ$. False.

The answer is (B), (C).` },
{ n: 10, pg: 27, ch: "atomic-structure", tp: "bohr-model", d: "medium",
  dr: r`The ratio fixes $Z_X/Z_Y=3/2$; the step is turning nuclear charge into ion charge $Z-1$.`,
  stem: r`$\ce{X^{a+}}$ and $\ce{Y^{b+}}$ are hydrogen-like species. The wavelength of light absorbed during the transition between the states with principal quantum numbers $n=1$ and $n=2$ of $\ce{X^{a+}}$ is $\lambda$. The wavelength of light absorbed during the transition between the states with principal quantum numbers $n=2$ and $n=4$ of $\ce{Y^{b+}}$ is $9\lambda$. The lowest possible value of $(a+b)$ is ____.`,
  key: "[3]", acc: [3],
  sol: r`$\dfrac1\lambda\propto Z^2\left(\dfrac1{n_1^2}-\dfrac1{n_2^2}\right)$.

$\ce{X}$: $Z_X^2\cdot\frac34$. $\ce{Y}$: $Z_Y^2\cdot\frac3{16}$. With $\lambda_Y=9\lambda_X$: $Z_X^2\cdot\frac34=9\cdot Z_Y^2\cdot\frac3{16}$, so $Z_X=\frac32Z_Y$.

A hydrogen-like ion has one electron, so $a=Z_X-1$ and $b=Z_Y-1$ with $b\ge1$. The smallest choice is $Z_Y=2$, $Z_X=3$: $a=2$, $b=1$, $a+b=3$.` },
{ n: 11, pg: 27, ch: "surface-chemistry", tp: "adsorption", d: "medium",
  dr: r`Equilibrium concentration comes from the pH through $K_a$; then a mass balance gives $x$.`,
  stem: r`At a given temperature, 0.45 g of acetic acid in 50 mL of water is shaken with 1.0 g of charcoal and the pH of the resulting solution is 3.0. Assume, the adsorption of acetic acid from the aqueous solution by charcoal follows Freundlich isotherm,
$$\frac xm=kC^{1/n}$$
If the plot of $\log_{10}(x/m)$ against $\log_{10}C$ gives a straight line with slope 1, the value of $k$ in $\text{L mol}^{-1}$ is ____.

Given: The molar mass of acetic acid is $60\ \text{g mol}^{-1}$.
The acid dissociation constant of acetic acid is $1.0\times10^{-5}$ at the given temperature.
$x$ is the mass (in grams) of acetic acid adsorbed.
$m$ is the mass (in grams) of charcoal.
$C$ is the equilibrium concentration of acetic acid in the solution after the adsorption is complete.
$k$ and $n$ are constants for acetic acid–charcoal system at the given temperature.`,
  key: "[1.45 to 1.52]", range: [1.45, 1.52],
  sol: r`Slope 1 means $n=1$, so $\dfrac xm=kC$.

Initially $\frac{0.45}{60}=7.5\times10^{-3}$ mol in $0.050$ L. At pH 3, $[\ce{H+}]=10^{-3}$, so $C\approx\dfrac{[\ce{H+}]^2}{K_a}=\dfrac{10^{-6}}{10^{-5}}=0.10\ \text{mol L}^{-1}$.

Left in solution: $0.10\times0.050=5.0\times10^{-3}$ mol; adsorbed $2.5\times10^{-3}$ mol $=0.15$ g. So $\dfrac xm=0.15$ and $k=\dfrac{0.15}{0.10}=1.5$. (Counting the ionised $10^{-3}$ M as well, $C=0.101$ and $k=1.46$; both lie in the accepted range.)` },
{ n: 12, pg: 28, ch: "solutions", tp: "colligative-properties", d: "hard",
  dr: r`$K_b$ must be built from $T_b$, $\Delta H_{\text{vap}}$ and an unknown solvent molar mass that cancels; then the van 't Hoff factor for a 1-to-4 dissociation.`,
  stem: r`In a solvent **S**, a compound **B** is partially dissociated into **C** and **D** as given below:
$$\ce{B <=> 2C + 2D}$$
**B**, **C** and **D** are non-volatile in nature. The molar mass of **B** is 10 times the molar mass of **S**. The standard boiling point and the standard enthalpy of vaporization of **S** are 400 K and $10R\ \text{J mol}^{-1}$, respectively ($R$ is the gas constant in $\text{J K}^{-1}\text{mol}^{-1}$). A solution of **B** in **S** with an initial concentration of **B** as 0.25% (mass/mass) has a boiling point of 408 K at 1 bar pressure. In this solution, the mole percent of **B** that has been dissociated is ____.`,
  key: "[31.60 to 33.33]", range: [31.60, 33.33],
  sol: r`Let the molar mass of **S** be $M$ (kg/mol); then **B** is $10M$.

$K_b=\dfrac{RT_b^2M}{\Delta_{\text{vap}}H}=\dfrac{R(400)^2M}{10R}=16000\,M$.

Molality of **B**: $\dfrac{0.25\times10^{-3}/(10M)}{99.75\times10^{-3}}=\dfrac{2.506\times10^{-4}}{M}$.

$\Delta T_b=iK_bm$: $8=i\times16000M\times\dfrac{2.506\times10^{-4}}{M}=4.01\,i$, so $i\approx2.0$.

$\ce{B <=> 2C + 2D}$ gives $i=1+4\alpha-\alpha=1+3\alpha$, so $\alpha\approx\frac13$: about $33\%$ of **B** is dissociated.` },
{ n: 13, pg: 28, ch: "coordination-compounds", tp: "isomerism", d: "medium",
  dr: r`Spatial counting on an octahedron: label the vertices by axis and enumerate the eight faces.`,
  stem: r`Consider that the coordinating atoms of the ligands in cis-$\ce{[Co(NH3)4Cl2]Cl}$ and mer-$\ce{[Co(NH3)3Cl3]}$ octahedral complexes are at the vertices of an octahedron. The sum of total number of the triangular faces in both the complexes having one N atom and two Cl atoms at their corners is____.`,
  key: "[6]", acc: [6],
  sol: r`Each face of an octahedron takes one vertex from each axis pair $(\pm x,\pm y,\pm z)$, giving 8 faces.

cis-$\ce{[Co(NH3)4Cl2]+}$: Cl at $+x,+y$. Faces with both Cl are $(+x,+y,\pm z)$, and $\pm z$ are N: 2 faces.

mer-$\ce{[Co(NH3)3Cl3]}$: Cl at $+x,-x,+y$; N at $-y,\pm z$. Two Cl and one N needs $\pm x$ (Cl), $+y$ (Cl) and $\pm z$ (N): 4 faces. With $-y$ the face has only one Cl.

Total $2+4=6$.` },
{ n: 14, pg: 28, ch: "polymers", tp: "condensation-polymers", d: "medium",
  dr: r`Identify glycine and 6-aminohexanoic acid, then count the water lost in one linear chain of 1000 units.`,
  stem: r`In the following reaction sequence, major products **X** and **Y** are acyclic monomers.
$$\ce{CH3I ->[1.\ KCN][2.\ H3O+,\ \Delta;\ 3.\ \text{red P},\ Br2;\ 4.\ NH3\ (excess)] X}$$
$$\ce{Caprolactam ->[H3O+][\Delta] Y}$$
500 mol of **X** completely reacts with 500 mol of **Y** to give 1 mol of a single biodegradable acyclic copolymer **Z** as the only product. The amount of **Z** formed in grams is ____.

Given:
Atomic mass (in amu): H : 1, C : 12, N : 14, O : 16, Br : 80`,
  key: "[85018 to 85138.02]", range: [85018, 85138.02],
  sol: r`$\ce{CH3I -> CH3CN -> CH3COOH}$; Hell–Volhard–Zelinsky gives $\ce{BrCH2COOH}$, and excess ammonia gives glycine $\ce{H2NCH2COOH}$ (**X**, 75 g/mol). Hydrolysis of caprolactam gives 6-aminohexanoic acid $\ce{H2N(CH2)5COOH}$ (**Y**, 131 g/mol).

One linear chain of $1000$ units forms $999$ amide bonds, each releasing $\ce{H2O}$ (nylon-2-nylon-6):

$m(\mathbf Z)=500\times75+500\times131-999\times18=37500+65500-17982=85018$ g.` },
{ n: 15, pg: 29, ch: "solutions", tp: "raoults-law", d: "medium",
  dr: r`Find $p^\circ_B$ from Raoult's law first, then compare ideal-gas and liquid molar volumes.`,
  para: P1516,
  stem: r`At 300 K, the ratio of the molar volume of pure B in vapour phase to its molar volume in liquid phase is ____.`,
  key: "[1991 to 2053]", range: [1991, 2053],
  sol: r`5 mol of B per 1000 g of A (20 mol): $x_B=\frac5{25}=0.2$, $x_A=0.8$.

$100=0.8\times105+0.2\,p^\circ_B\Rightarrow p^\circ_B=80$ mm Hg.

Vapour of pure B at 300 K is at its vapour pressure: $V_{\text{vap}}=\dfrac{RT}{p}=\dfrac{0.08\times300}{80/760}=228$ L/mol. Liquid: $V_{\text{liq}}=\dfrac{57}{0.5}=114$ mL $=0.114$ L.

Ratio $=\dfrac{228}{0.114}=2000$.` },
{ n: 16, pg: 29, ch: "solutions", tp: "raoults-law", d: "easy",
  dr: r`Dalton's law once $p^\circ_B$ is known.`,
  para: P1516,
  stem: r`The mole fraction of B in vapour phase which is in equilibrium with this solution is ____.`,
  key: "[0.16]", acc: [0.16],
  sol: r`From the previous part, $x_B=0.2$ and $p^\circ_B=80$ mm Hg (from $100=0.8\times105+0.2\,p^\circ_B$).

$y_B=\dfrac{x_Bp^\circ_B}{P}=\dfrac{0.2\times80}{100}=0.16$.` },
{ n: 17, pg: 30, ch: "organic-chemistry-basic-principles", tp: "quantitative-analysis", d: "hard",
  dr: r`Five-step sequence checked by the given molar mass of K, and the trap that nitro nitrogen is not estimated by Kjeldahl's method.`,
  para: P1718, media: M1718,
  stem: r`The volume of 1 M aqueous $\ce{H2SO4}$ required to completely neutralize the ammonia evolved from 5.72 g of **L** in Kjeldahl's method of nitrogen estimation is ____ mL.`,
  key: "[10]", acc: [10],
  sol: r`Friedel–Crafts acylation of m-xylene (at C4) gives 2,4-dimethylphenacyl chloride $\ce{ArCOCH2Cl}$; NaI exchanges Cl for I; 3-nitrophenoxide displaces I: **J** $=\ce{ArCOCH2OAr'}$ ($\ce{Ar}=$ 2,4-dimethylphenyl, $\ce{Ar'}=$ 3-nitrophenyl).

$\ce{NaBH4}$ reduces the ketone and $\ce{PBr3}$ replaces OH by Br: **K** $=\ce{ArCHBrCH2OAr'}$, $\ce{C16H16BrNO3}$, $192+16+80+14+48=350$ g/mol, as given.

**L** $=\ce{ArCH(NH2)CH2OAr'}$, $\ce{C16H18N2O3}$, $286$ g/mol. $5.72$ g is $0.020$ mol.

Kjeldahl's method converts amine nitrogen to ammonia but not nitro nitrogen, so $0.020$ mol $\ce{NH3}$ is evolved, needing $0.010$ mol $\ce{H2SO4}$: $10$ mL of 1 M acid.` },
{ n: 18, pg: 30, ch: "organic-chemistry-basic-principles", tp: "quantitative-analysis", d: "medium",
  dr: r`Same sequence as the previous part; one sulphur per molecule of M.`,
  para: P1718, media: M1718,
  stem: r`In sulphur estimation by Carius method, the amount of $\ce{BaSO4}$ formed from 3.79 g of **M** is ____ g.`,
  key: "[2.33]", acc: [2.33],
  sol: r`**K** $=\ce{ArCHBrCH2OAr'}$ (see the previous part). $\ce{PhS-}$ displaces bromide: **M** $=\ce{ArCH(SPh)CH2OAr'}$, $\ce{C22H21NO3S}$, $264+21+14+48+32=379$ g/mol.

$3.79$ g is $0.010$ mol of **M**, containing $0.010$ mol S, which gives $0.010$ mol $\ce{BaSO4}$ $=0.010\times233=2.33$ g.` },
];

const r = String.raw;
const P1516 = r`A container of height 2 m, length 2 m and breadth 1 m is made of insulating vertical walls and two large area horizontal metal plates ($\mathrm M_1$ and $\mathrm M_2$) which extend far beyond the vertical walls in all directions. The container is partitioned into two equal chambers with a thin insulating vertical wall. The partition wall contains a small hole of cross-sectional area $\sqrt{10}\ \text{cm}^2$ near its bottom edge. Initially the hole is closed and the left chamber of the container is completely filled with a liquid of dielectric constant $\epsilon_r=15$ and the right chamber is empty ($\epsilon_r=1$). At time $t=0$, the hole is opened and the liquid flows from the left chamber to the right chamber. In both the chambers, the space above the liquid has $\epsilon_r=1$ and is maintained at atmospheric pressure. The schematic of the container at a time $t>0$ is shown in the figure.

[Given: acceleration due to gravity is $10\ \text{m s}^{-2}$.]`;
const M1516 = [["adv-2026-p2-phy-15/container.svg", "Two horizontal metal plates M1 (top) and M2 (bottom), 2 m apart, extending beyond the container. Between them a container 2 m long split by a thin vertical partition into two chambers 1 m long each, with a small hole at the bottom of the partition. The left chamber holds liquid with relative permittivity 15 to a high level; the right chamber has a shallow layer of the same liquid; the space above the liquid in both is marked relative permittivity 1."]];
const P1718 = r`A uniform circular disk of radius $0.2$ m and mass $1$ kg is pivoted at its top point $C$ such that it can rotate freely around $C$ in the $XY$ plane, as shown in the figure. Initially, when the disk is at rest, a particle of mass $20$ g, travelling along negative $x$ direction in the $XY$ plane with speed $100\ \text{m s}^{-1}$, hits the circumference of the disk at a point $P$. After collision the particle moves along negative $y$ direction at a speed of $90\ \text{m s}^{-1}$.

[Given: the acceleration due to gravity $(\vec g)=-10\,\hat j\ \text{m s}^{-2}$]`;
const M1718 = [["adv-2026-p2-phy-17/disk.svg", "A disk with centre O hangs from the pivot C at its top point. The radius OP makes 45 degrees with the downward vertical through O, with P on the lower right of the rim. A particle m approaches P moving in the negative x direction and leaves moving in the negative y direction. Axes: x to the right, y upward."]];
export default [
{ n: 1, pg: 10, ch: "current-electricity", tp: "drift-velocity", d: "easy",
  dr: r`Wire resistance from conductivity, current from the circuit, electron density from density and atomic mass.`,
  stem: r`A metal wire of cross-sectional area $0.5\ \text{mm}^2$ and length $100$ m is connected across a battery of e.m.f. $2$ V and internal resistance $1\ \Omega$. The density, atomic mass and electrical conductivity of the metal are $6.35\times10^3\ \text{kg m}^{-3}$, $63.5$ gm/mole and $2\times10^8\ \text{mho m}^{-1}$, respectively. Assuming one conduction electron per atom of the metal, the drift velocity (in $\text{mm s}^{-1}$) of the electrons in the wire is:

[Take Avogadro's number as $6\times10^{23}$ and charge of the electron as $1.6\times10^{-19}$ C.]`,
  opts: ["0.052", "0.104", "0.208", "0.156"], key: "C",
  sol: r`$R=\dfrac{L}{\sigma A}=\dfrac{100}{2\times10^8\times0.5\times10^{-6}}=1\ \Omega$, so $I=\dfrac{2}{1+1}=1$ A.

$n=\dfrac{\rho N_A}{M}=\dfrac{6.35\times10^3\times6\times10^{23}}{63.5\times10^{-3}}=6\times10^{28}\ \text{m}^{-3}$.

$v_d=\dfrac{I}{neA}=\dfrac{1}{6\times10^{28}\times1.6\times10^{-19}\times0.5\times10^{-6}}=2.08\times10^{-4}\ \text{m s}^{-1}=0.208\ \text{mm s}^{-1}$. The answer is (C).` },
{ n: 2, pg: 10, ch: "modern-physics", tp: "radioactive-decay", d: "easy",
  dr: r`Production at constant rate with decay: solve $dN/dt=\alpha-\lambda N$ and turn activity into heating power.`,
  stem: r`A nuclear reactor starts producing a radioactive nuclide $X$ from $t=0$, at a constant rate of $\alpha$ per second. Each decay of $X$ produces energy $E_0$, which is utilized to heat a liquid of mass $m$ and specific heat $s$. Assuming no heat loss from the liquid and taking $\lambda$ as the decay constant of $X$, the rate of increase in the temperature of the liquid is:`,
  opts: [r`$\dfrac{\alpha E_0}{ms}\left(1-e^{-\lambda t}\right)$`, r`$\dfrac{\alpha E_0}{ms}\left(e^{\lambda t}-1\right)$`, r`$\dfrac{\lambda E_0}{ms}\left(1-e^{-\lambda t}\right)$`, r`$\dfrac{E_0}{ms}\left(\alpha-\lambda e^{-\lambda t}\right)$`], key: "A",
  sol: r`$\dfrac{dN}{dt}=\alpha-\lambda N$ with $N(0)=0$ gives $N=\dfrac\alpha\lambda\left(1-e^{-\lambda t}\right)$, so the activity is $\lambda N=\alpha\left(1-e^{-\lambda t}\right)$.

Heating power $=E_0\alpha\left(1-e^{-\lambda t}\right)=ms\dfrac{dT}{dt}$, so $\dfrac{dT}{dt}=\dfrac{\alpha E_0}{ms}\left(1-e^{-\lambda t}\right)$. The answer is (A).` },
{ n: 3, pg: 10, ch: "ray-optics", tp: "prism", d: "medium",
  dr: r`The smallest minimum deviation occurs at the smallest refractive index, found by minimising $n(\lambda)$.`,
  stem: r`A beam of polychromatic light passes through a thin prism of prism angle $6^\circ$. The refractive index of the material of the prism varies with wavelength $(\lambda)$ as $n(\lambda)=\alpha\lambda+\dfrac{\beta}{\lambda^2}$, where $\alpha=3\ \mu\text{m}^{-1}$ and $\beta=0.096\ \mu\text{m}^2$. If $\lambda_{\min}$ is the wavelength at which the angle of minimum deviation $D_m$ is smallest, then the correct value of $D_m$ at $\lambda_{\min}$ is`,
  opts: [r`$6.4^\circ$`, r`$4.8^\circ$`, r`$3.2^\circ$`, r`$2.4^\circ$`], key: "B",
  sol: r`For a thin prism $D_m=(n-1)A$, smallest when $n$ is smallest.

$\dfrac{dn}{d\lambda}=\alpha-\dfrac{2\beta}{\lambda^3}=0\Rightarrow\lambda^3=\dfrac{2\times0.096}{3}=0.064$, so $\lambda_{\min}=0.4\ \mu$m.

$n=3\times0.4+\dfrac{0.096}{0.16}=1.2+0.6=1.8$ and $D_m=0.8\times6^\circ=4.8^\circ$. The answer is (B).` },
{ n: 4, pg: 11, ch: "gravitation", tp: "orbital-motion", d: "hard",
  dr: r`Needs the effective potential and its curvature at the circular radius, not a standard formula.`,
  stem: r`A particle of mass $m$, and angular momentum $\ell$ is moving in a circular orbit of radius $r_0$ under the influence of an attractive force $\vec F(r)=-\dfrac{k}{r^2}\hat r$. Keeping its angular momentum unchanged, the particle is displaced radially by a small distance $\delta r\ll r_0$, due to which its radial distance varies periodically. The corresponding time period is:`,
  opts: [r`$\dfrac{2\pi\ell^3}{mk^2}$`, r`$2\pi\sqrt{\dfrac mk}$`, r`$\dfrac{2\pi\ell^3}{3mk^2}$`, r`$\dfrac{2\pi\ell^3}{5mk^2}$`], key: "A",
  sol: r`Radial motion is governed by $U_{\text{eff}}(r)=\dfrac{\ell^2}{2mr^2}-\dfrac kr$. The circular orbit has $U'_{\text{eff}}(r_0)=0$: $\dfrac{\ell^2}{mr_0^3}=\dfrac k{r_0^2}$, so $r_0=\dfrac{\ell^2}{mk}$.

$U''_{\text{eff}}(r_0)=\dfrac{3\ell^2}{mr_0^4}-\dfrac{2k}{r_0^3}=\dfrac{3k}{r_0^3}-\dfrac{2k}{r_0^3}=\dfrac k{r_0^3}$.

$\omega^2=\dfrac{U''}{m}=\dfrac{k}{mr_0^3}=\dfrac{m^2k^4}{\ell^6}$, so $T=\dfrac{2\pi}\omega=\dfrac{2\pi\ell^3}{mk^2}$. The answer is (A).` },
{ n: 5, pg: 13, ch: "ray-optics", tp: "prism", d: "hard",
  dr: r`Requires seeing that the mirror reflection makes $i_2=e_1$, then combining the two minimum-deviation conditions and the figure's angle $\theta$.`,
  stem: r`Consider two isosceles prisms 1 and 2 with prism angles $A_1$ and $A_2$ and refractive indices $n_1$ and $n_2$, respectively, as shown in the figure. The faces $a_1b_1$ and $a_2b_2$ are parallel to each other and perpendicular to the mirror $M$. If a ray of light is incident on the face $a_1c_1$ and emerges from the face $a_2c_2$, then the correct statement(s) is/are:`,
  media: [["adv-2026-p2-phy-05/prisms.png", "Prism 1 (vertices a1, b1, c1, apex angle A1 at a1, index n1) and prism 2 (vertices a2, b2, c2, apex angle A2 at a2, index n2) stand on either side of a horizontal mirror M, with faces a1b1 and a2b2 vertical and facing each other. A horizontal ray enters face a1c1 at incidence angle i1, leaves face a1b1 at angle e1, reflects from M, enters face a2b2 at angle i2 and leaves face a2c2 at angle e2 as a horizontal ray. Dashed lines drawn upward from a1 and a2 meet above the mirror at angle theta."]],
  opts: [r`If both the prisms are at minimum deviation condition, then $\dfrac{n_2}{n_1}=\sin\left(\dfrac{A_1}2\right)\Big/\sin\left(\dfrac{A_2}2\right)$.`, r`If prism 2 is at minimum deviation condition, then $\sin i_1=n_2\sin\left(\dfrac{A_2}2\right)$ is always true.`, r`If both the prisms 1 and 2 are thin and are at minimum deviation condition with angles of deviation $\delta_{m1}$ and $\delta_{m2}$, respectively, then $\theta=\dfrac{\delta_{m1}}{2(n_1-1)}+\dfrac{\delta_{m2}}{2(n_2-1)}$.`, r`If prism 1 is at minimum deviation condition, then $\sin i_2=n_1\sin\left(\dfrac{A_1}2\right)$ is always true.`], key: "ACD",
  sol: r`The faces $a_1b_1$ and $a_2b_2$ are vertical and the mirror is horizontal, so their normals are horizontal and reflection at $M$ keeps the ray's angle with the horizontal. Hence $i_2=e_1$.

At minimum deviation a prism is traversed symmetrically: $\sin i=\sin e=n\sin\frac A2$.

(D) Prism 1 at minimum deviation: $\sin e_1=n_1\sin\frac{A_1}2$, and $i_2=e_1$. True whatever prism 2 does.

(B) Prism 2 at minimum deviation fixes $\sin i_2=\sin e_1=n_2\sin\frac{A_2}2$, but $i_1=e_1$ only if prism 1 is also at minimum deviation. Not always true.

(A) Both at minimum deviation: $n_1\sin\frac{A_1}2=\sin e_1=\sin i_2=n_2\sin\frac{A_2}2$, so $\dfrac{n_2}{n_1}=\dfrac{\sin(A_1/2)}{\sin(A_2/2)}$. True.

(C) In the figure each dashed line from $a_1$ ($a_2$) makes half the prism angle with the vertical face $a_1b_1$ ($a_2b_2$), so $\theta=\frac{A_1}2+\frac{A_2}2$. For thin prisms $\delta_m=(n-1)A$, so $\theta=\dfrac{\delta_{m1}}{2(n_1-1)}+\dfrac{\delta_{m2}}{2(n_2-1)}$. True.

The answer is (A), (C), (D).` },
{ n: 6, pg: 13, ch: "magnetic-effects-of-current", tp: "charged-particle-in-magnetic-field", d: "medium",
  dr: r`Two stages; the key observation is that $\vec B\parallel\hat j$ leaves the vertical motion to gravity alone.`,
  stem: r`In a vacuum chamber, a particle of charge $1\ \mu$C and mass $1$ mg is projected with a velocity $(\hat i+2\hat j)\ \text{m s}^{-1}$ from the $XZ$ plane at time $t=0$ in an electric field of $1\,\hat i\ \text{V m}^{-1}$. At $t=0.2$ s, the electric field is switched off and a magnetic field of $6\,\hat j$ T is switched on. The acceleration due to gravity is $-10\,\hat j\ \text{m s}^{-2}$. Correct option(s) is/are:`,
  opts: [r`The vertical distance of the particle from the $XZ$ plane at $t=0.3$ s is $15$ cm.`, r`The vertical distance of the particle from the $XZ$ plane at $t=0.4$ s is $10$ cm.`, r`The radius of the trajectory of the particle for $t>0.2$ s is $20$ cm.`, r`The particle will be in the $XZ$ plane at $t=0.35$ s.`], key: "AC",
  sol: r`$q/m=10^{-6}/10^{-6}=1$ C/kg.

$0\le t\le0.2$ s: $a_x=qE/m=1\ \text{m s}^{-2}$, $a_y=-10\ \text{m s}^{-2}$. At $t=0.2$ s: $v_x=1.2$, $v_y=2-2=0$, $y=2(0.2)-5(0.2)^2=0.2$ m.

$t>0.2$ s: $\vec B=6\hat j$ acts only on the velocity in the $XZ$ plane: circular motion there with $r=\dfrac{mv}{qB}=\dfrac{1.2}{6}=0.2$ m $=20$ cm. (C) true.

Vertically only gravity acts, from rest: $y=0.2-5(t-0.2)^2$.
At $t=0.3$ s: $y=0.15$ m $=15$ cm. (A) true.
At $t=0.4$ s: $y=0$, not $10$ cm. (B) false. The particle reaches the $XZ$ plane at $t=0.4$ s, not $0.35$ s. (D) false.

The answer is (A), (C).` },
{ n: 7, pg: 14, ch: "electrostatics", tp: "electric-potential", d: "medium",
  dr: r`Equal-magnitude potentials give an Apollonius circle (or a bisector for $|m|=1$); each option is a short algebra check.`,
  stem: r`Two charges $Q_1=q$ and $Q_2=mq$ are placed at the points $P_1(a,b)$ and $P_2(ma,mb)$, respectively, in the $XY$ plane, where $a,b\ne0$ and $m\ne0,1$. If $V_1$ is the potential at a point in the $XY$ plane due to charge $Q_1$ and $V_2$ is the potential at that point due to charge $Q_2$. Correct statement(s) for the points at which $|V_1|=|V_2|$ is/are:`,
  opts: [r`For $m=-1$, locus of these points is $ax+by=0$.`, r`For $m=2$, the locus of these points is a circle of radius $\dfrac23\sqrt{a^2+b^2}$ centered at $\left(\dfrac23a,\dfrac23b\right)$`, r`For $m=-2$, the locus of these points is a circle of radius $2\sqrt{a^2+b^2}$ centered at $(2a,2b)$`, r`For $m=-3$, locus of these points is $3bx+3ay=0$.`], key: "ABC",
  sol: r`$|V_1|=|V_2|\iff\dfrac{|q|}{r_1}=\dfrac{|m||q|}{r_2}\iff r_2^2=m^2r_1^2$, where $r_1,r_2$ are distances to $P_1,P_2$.

(A) $m=-1$, $P_2=(-a,-b)$, $r_1=r_2$: the perpendicular bisector through the origin, $ax+by=0$. True.

(B) $m=2$: $(x-2a)^2+(y-2b)^2=4[(x-a)^2+(y-b)^2]\iff x^2+y^2-\frac43ax-\frac43by=0$: centre $\left(\frac23a,\frac23b\right)$, radius $\frac23\sqrt{a^2+b^2}$. True.

(C) $m=-2$: $(x+2a)^2+(y+2b)^2=4[(x-a)^2+(y-b)^2]\iff x^2+y^2-4ax-4by=0$: centre $(2a,2b)$, radius $2\sqrt{a^2+b^2}$. True.

(D) $m=-3$, $|m|\ne1$: the locus is a circle, not a line. False.

The answer is (A), (B), (C).` },
{ n: 8, pg: 14, ch: "electrostatics", tp: "dipole-in-field", d: "hard",
  dr: r`Energy conservation for a rotating dipole, plus noticing that the same angular speed recurs at a second angle.`,
  stem: r`Consider an electric dipole comprising two charges $+q$ and $-q$ each with mass $m$, separated by a fixed distance $d$ and initially at rest with its dipole moment pointing along $\hat i$. A uniform electric field $E\hat j$ is turned on at time $t=0$ and it is turned off at $t=t_f$, when the dipole moment makes an angle $\theta_f$ with $\hat i$. Neglecting any sources of energy loss, correct option(s) is/are:`,
  opts: [r`The center of mass of the dipole is deflected towards $\hat j$ in the presence of the field.`, r`If the magnitude of the final angular velocity $\omega_f=\sqrt{\dfrac{2qE}{md}}$, then $\theta_f=\dfrac\pi6$.`, r`If $\theta_f=\pi/3$, then the change in kinetic energy of the dipole is given by $2\sqrt3\,qEd$.`, r`For $\theta_f=\pi/4$, the dipole rotates around its center of mass with a constant angular velocity after $t>t_f$.`],
  key: "BD or D", status: "more_than_one_accepted", acc: [["B", "D"], ["D"]],
  sol: r`(A) The net force in a uniform field is zero, so the centre of mass stays at rest. False.

With $\theta$ measured from $\hat i$ towards $\hat j$, $U=-\vec p\cdot\vec E=-qEd\sin\theta$, so the kinetic energy gained is $qEd\sin\theta_f$. The moment of inertia about the centre is $I=2m\left(\frac d2\right)^2=\frac{md^2}2$.

(C) $\theta_f=\frac\pi3$: $\Delta K=\frac{\sqrt3}2qEd$, not $2\sqrt3\,qEd$. False.

(B) $\frac12\cdot\frac{md^2}2\omega_f^2=qEd\sin\theta_f$ gives $\omega_f^2=\frac{4qE\sin\theta_f}{md}$. With $\omega_f^2=\frac{2qE}{md}$, $\sin\theta_f=\frac12$, so $\theta_f=\frac\pi6$. The dipole swings between $0$ and $\pi$, though, so the same speed occurs at $\theta_f=\frac{5\pi}6$; the statement holds only on the first approach.

(D) After the field is off there is no torque, so the angular velocity stays constant. True.

The official key accepts "BD or D", which reflects the ambiguity in (B).` },
{ n: 9, pg: 15, ch: "thermodynamics", tp: "thermodynamic-processes", d: "medium",
  dr: r`Three processes in sequence; treating the sudden compression as adiabatic and using the given $9^{1/3}$ is the key step.`,
  stem: r`Ten moles of an ideal monoatomic gas, initially in state $\boldsymbol a$ at atmospheric pressure and temperature $T_a=27^\circ$C, is enclosed in a metal cylinder of volume $V_0$ fitted with a frictionless piston. The gas is suddenly compressed to state $\boldsymbol b$ with volume $V_0/3$. Now, keeping the piston stationary, the cylinder is submerged in a water bath of temperature $11^\circ$C until the gas reaches the temperature of the water bath, which is denoted as state $\boldsymbol c$. Finally, while still in the water bath, the piston is brought slowly to its initial position, which is denoted as state $\boldsymbol f$. If $R$ is universal gas constant, then the correct option(s) is/are:

[Given: $9^{1/3}=2.08$]`,
  media: [["adv-2026-p2-phy-09/pv-diagram.svg", "Diagram for option (A): P against V. From a at the larger volume, a curve rises to b at the smaller volume (arrow towards b); a vertical drop at constant volume from b to c; a flatter curve from c back to f at the larger volume, with f just below a."]],
  opts: [r`The schematic P-V diagram of the processes described above is shown in the figure.`, r`The change in internal energy in going from state $\boldsymbol a$ to $\boldsymbol b$ is $4860R$.`, r`The net change in the internal energy in the whole process is $-240R$.`, r`The pressure and temperature of the state $\boldsymbol b$ are $2.08$ times the atmospheric pressure and $624$ K, respectively.`], key: "ABC",
  sol: r`$a\to b$ is sudden, so adiabatic ($\gamma=\frac53$): $T_b=300\times3^{2/3}=300\times9^{1/3}=624$ K and $P_b=P_0\times3^{5/3}=3\times2.08\,P_0=6.24\,P_0$. (D) has the wrong pressure. False.

(B) $\Delta U_{ab}=nC_V\Delta T=10\times\frac32R\times324=4860R$. True.

(C) The gas ends at $284$ K: $\Delta U=10\times\frac32R\times(284-300)=-240R$. True.

(A) $a\to b$ adiabatic compression (steep curve up to the left), $b\to c$ isochoric cooling (vertical drop), $c\to f$ slow isothermal expansion at $284$ K back to $V_0$, ending below $a$. The figure matches. True.

The answer is (A), (B), (C).`,
  orig: r`(A) The schematic P-V diagram of the processes described above is: [figure]` },
{ n: 10, pg: 16, ch: "units-and-measurements", tp: "measuring-instruments", d: "easy",
  dr: r`Find the zero error from the known wire, then correct the second reading.`,
  stem: r`Two thin wires, Wire-1 of diameter $0.650$ mm and Wire-2 of unknown diameter $d$ are given. To obtain the value of $d$, the diameters of the two wires are measured with a screw gauge. The screw gauge has a pitch of $0.5$ mm and there are $100$ divisions on the circular scale (CS). The smallest division on the linear scale (LS) is $0.5$ mm. The table shows the readings of LS and CS for the measurements. The value of $d$ (in µm) is:

| | LS (mm) | CS |
|---|---|---|
| Wire-1 | 0.5 | 42 |
| Wire-2 | 1.5 | 95 |`,
  key: "[1915]", acc: [1915],
  sol: r`Least count $=\dfrac{0.5}{100}=0.005$ mm.

Wire-1 reads $0.5+42\times0.005=0.710$ mm against a true $0.650$ mm, so the zero error is $+0.060$ mm.

Wire-2 reads $1.5+95\times0.005=1.975$ mm; corrected $d=1.975-0.060=1.915$ mm $=1915\ \mu$m.` },
{ n: 11, pg: 16, ch: "units-and-measurements", tp: "errors", d: "medium",
  dr: r`Error propagation through $\lambda=a\sin\theta$ with the angle error converted to radians.`,
  stem: r`In a single slit diffraction experiment, a slit of width $(0.016\pm0.002)$ mm is used to measure the wavelength of a monochromatic light source. In the diffraction pattern, the angular distance between the central maximum and first minimum is measured to be $(2^\circ\pm40')$. The value of the fractional error in the measurement of wavelength is:

[Given: $\sin(2^\circ)=0.035$]`,
  key: "[0.43 to 0.50]", range: [0.43, 0.50],
  sol: r`First minimum: $\lambda=a\sin\theta$, so $\dfrac{\Delta\lambda}\lambda=\dfrac{\Delta a}a+\cot\theta\,\Delta\theta$.

$\dfrac{\Delta a}a=\dfrac{0.002}{0.016}=0.125$. $\Delta\theta=40'=\frac23^\circ=0.01164$ rad and $\cot2^\circ\approx\dfrac1{0.035}=28.6$, so $\cot\theta\,\Delta\theta\approx0.333$.

$\dfrac{\Delta\lambda}\lambda\approx0.125+0.333=0.46$.` },
{ n: 12, pg: 17, ch: "wave-optics", tp: "polarisation", d: "medium",
  dr: r`Brewster's law at the water–medium interface, then Snell's law through parallel layers back to water.`,
  stem: r`As shown in the figure, a ray $AB$ of unpolarized light enters from water of refractive index $n_w=4/3$ into a medium of refractive index $n_p=4/\sqrt3$ after passing through a glass plate of refractive index $n_g=1.5$ and a layer of water. At a particular incident angle $i$ the reflected ray $CD$ is polarized in the direction as shown in the figure. The value of $i$ (in degrees) is:`,
  media: [["adv-2026-p2-phy-12/layers.png", "Horizontal layers from bottom to top: water (n_w = 4/3), glass plate (n_g = 1.5), water layer (n_w = 4/3), medium (n_p = 4/root 3). Ray AB comes up through the bottom water at angle i to the normal, refracts through glass and water, reflects at the water to medium interface (part transmits), and returns down through water and glass, leaving at C as ray CD into the bottom water. CD is marked with dots only (polarised perpendicular to the plane of the figure)."]],
  key: "[60]", acc: [60],
  sol: r`$CD$ is completely polarised, so reflection at the water–medium interface happens at Brewster's angle: $\tan\theta_B=\dfrac{n_p}{n_w}=\dfrac{4/\sqrt3}{4/3}=\sqrt3$, $\theta_B=60^\circ$.

For parallel layers $n\sin\theta$ is the same in every layer, and the ray starts and reaches the interface in water, so $n_w\sin i=n_w\sin\theta_B$ and $i=60^\circ$.` },
{ n: 13, pg: 17, ch: "current-electricity", tp: "galvanometer-and-meters", d: "hard",
  dr: r`The usual approximation $G=R_2$ does not hold; the exact half-deflection condition must be solved for $R_1$ first.`,
  stem: r`As shown in the figure, the resistance of a galvanometer $G$ can be found by the half-deflection method. Here the resistance $R_2$ is adjusted such that when the key $K$ is closed the deflection in the galvanometer becomes half of the value as compared to when $K$ is open. Half-deflection is obtained at $R_2=4\ \Omega$ and thus the galvanometer resistance is found to be $6\ \Omega$. In this half-deflection condition the current (in mA) through the resistor $R_1$ is:`,
  media: [["adv-2026-p2-phy-13/circuit.svg", "A 10 V cell in series with resistor R1 and galvanometer G. The variable resistor R2 in series with key K is connected in parallel with G."]],
  key: "[690 to 710]", range: [690, 710],
  sol: r`Key open: $I_g=\dfrac{E}{R_1+G}$.

Key closed: $I_g'=\dfrac{E}{R_1+\frac{R_2G}{R_2+G}}\cdot\dfrac{R_2}{R_2+G}=\dfrac{ER_2}{R_1(R_2+G)+R_2G}$.

$I_g'=\frac12I_g$: $2R_2(R_1+G)=R_1(R_2+G)+R_2G\Rightarrow R_1(G-R_2)=R_2G\Rightarrow R_1=\dfrac{4\times6}{6-4}=12\ \Omega$.

With $K$ closed the parallel pair is $\dfrac{24}{10}=2.4\ \Omega$, so the current through $R_1$ is $\dfrac{10}{12+2.4}=0.694$ A $\approx694$ mA.` },
{ n: 14, pg: 17, ch: "units-and-measurements", tp: "dimensional-analysis", d: "easy",
  dr: r`Recognise $\sqrt{\mu_0/\epsilon_0}$ as a resistance and scale the ohm.`,
  stem: r`In a new system of units, the units of mass, length, time and current are $5$ kg, $5$ m, $5$ s and $5$ A, respectively. If $\mu_0$ and $\epsilon_0$ are the permeability and permittivity of free space, respectively, then in this new system of units, the magnitude of one SI unit of $\sqrt{\mu_0/\epsilon_0}$, is:`,
  key: "[25]", acc: [25],
  sol: r`$\sqrt{\mu_0/\epsilon_0}$ is an impedance, unit ohm: $[\text{M}\,\text{L}^2\text{T}^{-3}\text{A}^{-2}]$.

The new unit of resistance is $\dfrac{5\cdot5^2}{5^3\cdot5^2}\ \Omega=\dfrac1{25}\ \Omega$, so one ohm is $25$ new units.` },
{ n: 15, pg: 19, ch: "fluid-mechanics", tp: "bernoulli-and-efflux", d: "medium",
  dr: r`Efflux driven by the level difference; $\sqrt{h_1-h_2}$ falls linearly in time.`,
  para: P1516, media: M1516,
  stem: r`The height (in m) of the liquid in left chamber at $t=500$ s is:`,
  key: "[1.25]", acc: [1.25],
  sol: r`Each chamber has base $1\ \text{m}\times1\ \text{m}$, so $h_1+h_2=2$ m. The flow speed through the hole is $\sqrt{2g(h_1-h_2)}$.

With $u=h_1-h_2=2h_1-2$: $\dfrac{du}{dt}=2\dfrac{dh_1}{dt}=-2a\sqrt{2gu}$ (area $1\ \text{m}^2$), so $\dfrac{d\sqrt u}{dt}=-a\sqrt{2g}=-\sqrt{10}\times10^{-4}\times\sqrt{20}=-\sqrt2\times10^{-3}\ \text{m}^{1/2}\text{s}^{-1}$.

At $t=500$ s: $\sqrt u=\sqrt2-\frac{\sqrt2}2=\frac{\sqrt2}2$, so $u=0.5$ m and $h_1=\dfrac{2+0.5}2=1.25$ m.` },
{ n: 16, pg: 19, ch: "capacitance", tp: "combination-of-capacitors", d: "medium",
  dr: r`Each chamber is a series dielectric stack, the two chambers are in parallel, and the region outside the container cancels in the difference.`,
  para: P1516, media: M1516,
  stem: r`The difference in the capacitance (in F) between the metal plates at $t=0$ and that at $t=500$ s is $(8-n)\epsilon_0$, where $\epsilon_0$ is the permittivity of free space. The value of $n$ is:`,
  key: "[1.90 to 2.10]", range: [1.90, 2.10],
  sol: r`The plates outside the container contribute the same capacitance at both times, so only the two $1\ \text{m}^2$ columns matter. A column with liquid height $h$ is a series stack: $C=\dfrac{\epsilon_0\cdot1}{h/15+(2-h)}$.

$t=0$: left $h=2$: $7.5\epsilon_0$; right $h=0$: $0.5\epsilon_0$. Total $8\epsilon_0$.

$t=500$ s: left $h=1.25$: $\dfrac{\epsilon_0}{0.0833+0.75}=1.2\epsilon_0$; right $h=0.75$: $\dfrac{\epsilon_0}{0.05+1.25}=0.769\epsilon_0$. Total $1.97\epsilon_0$.

Difference $=(8-1.97)\epsilon_0$, so $n\approx1.97$.` },
{ n: 17, pg: 20, ch: "rotational-motion", tp: "conservation-of-angular-momentum", d: "hard",
  dr: r`Angular momentum about the pivot with the particle's position worked out from the 45° geometry, then energy for the rise.`,
  para: P1718, media: M1718,
  stem: r`After the collision the disk starts to rotate around point $C$ in the $XY$ plane. The maximum change in the height (in m) of its center $O$ is:`,
  key: "[0.14 to 0.16]", range: [0.14, 0.16],
  sol: r`Take $C$ as origin. $O=(0,-0.2)$ and $P=O+0.2(\sin45^\circ,-\cos45^\circ)=(0.1414,-0.3414)$ m.

The pivot's impulse passes through $C$, so angular momentum about $C$ is conserved ($L_z=xp_y-yp_x$):
before, particle $\vec p=(-2,0)$: $L=-(-0.3414)(-2)=-0.683$; after, particle $\vec p=(0,-1.8)$: $L=0.1414\times(-1.8)=-0.255$.

Disk: $L=-0.428\ \text{kg m}^2\text{s}^{-1}$. $I_C=\frac12MR^2+MR^2=0.06\ \text{kg m}^2$, so $\omega=7.14$ rad/s and $K=\frac{L^2}{2I}=1.53$ J.

Rise of $O$: $h=\dfrac{K}{Mg}=0.153$ m (less than $2R$, so the disk swings back).` },
{ n: 18, pg: 20, ch: "rotational-motion", tp: "conservation-of-angular-momentum", d: "medium",
  dr: r`Kinetic energy before and after, using the disk's energy from the angular-momentum step.`,
  para: P1718, media: M1718,
  stem: r`Amount of energy loss (in J) in the collision is:`,
  key: "[17 to 18]", range: [17, 18],
  sol: r`Particle kinetic energy: before $\frac12(0.02)(100)^2=100$ J, after $\frac12(0.02)(90)^2=81$ J.

From angular momentum about $C$ (see the previous question) the disk gets $L=0.428\ \text{kg m}^2\text{s}^{-1}$ with $I_C=0.06\ \text{kg m}^2$, so $K_{\text{disk}}=\frac{L^2}{2I_C}=1.53$ J.

Loss $=100-81-1.53=17.5$ J.` },
];

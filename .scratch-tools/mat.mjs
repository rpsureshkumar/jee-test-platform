const r = String.raw;
const P1516 = r`Consider the curve $C_1$ given by
$$y=e^{-x}\qquad\text{for } x\in[0,10\pi],$$
and the curve $C_2$ given by
$$y=e^{-x}(\sin x+\cos x)\qquad\text{for } x\in[0,10\pi].$$
Let $n$ be the total number of points of intersection of the curves $C_1$ and $C_2$.

Suppose that $\alpha_1,\alpha_2,\dots,\alpha_n\in[0,10\pi]$ are the $x$-coordinates of the points of intersection of the curves $C_1$ and $C_2$ such that
$$\alpha_1<\alpha_2<\cdots<\alpha_n.$$`;
const P1718 = r`Consider the ellipses given by
$$x^2+4y^2=1\qquad\text{and}\qquad 4x^2+y^2=1.$$`;
export default [
{ n: 1, pg: 1, ch: "vector-algebra", tp: "vector-product", d: "easy",
  dr: r`Two norm equations and one dot product give $|\vec a|^2$, $|\vec b|^2$ and $\vec a\cdot\vec b$; the area is half a cross product.`,
  stem: r`Let $\vec a,\ \vec b$ be two vectors, and let $P,Q$ and $R$ be the points with position vectors $\vec a$, $\vec b$ and $\vec a+\vec b$, respectively, with respect to the origin $O$. If $|\vec a+\vec b|=\sqrt{21}$, $|\vec a-\vec b|=3$, and $\vec a$ and $(\vec a-\vec b)$ are perpendicular to each other, then the area of the triangle $OPR$ is`,
  opts: [r`$\sqrt3$`, r`$\dfrac{\sqrt3}{2}$`, r`$\dfrac{3\sqrt3}{2}$`, r`$\dfrac32$`], key: "C",
  sol: r`From $\vec a\cdot(\vec a-\vec b)=0$, $|\vec a|^2=\vec a\cdot\vec b$.

Adding and subtracting $|\vec a+\vec b|^2=21$ and $|\vec a-\vec b|^2=9$: $|\vec a|^2+|\vec b|^2=15$ and $4\,\vec a\cdot\vec b=12$, so $\vec a\cdot\vec b=3=|\vec a|^2$ and $|\vec b|^2=12$.

Area of $OPR=\tfrac12|\vec a\times(\vec a+\vec b)|=\tfrac12|\vec a\times\vec b|$, and $|\vec a\times\vec b|^2=|\vec a|^2|\vec b|^2-(\vec a\cdot\vec b)^2=36-9=27$.

Area $=\tfrac12\cdot3\sqrt3=\dfrac{3\sqrt3}{2}$. The answer is (C).` },
{ n: 2, pg: 1, ch: "conic-sections", tp: "parabola", d: "easy",
  dr: r`Parametric form: perpendicular tangents need $t_1t_2=-1$, then the focal distance is $x+a$.`,
  stem: r`Let $T$ be the tangent to the parabola $y^2=16x$ at the point $(64,32)$. Let $L$ be the tangent to the same parabola at another point $(x_1,y_1)$ on the parabola. If $L$ and $T$ are perpendicular to each other, then the distance between the point $(x_1,y_1)$ and the focus of the parabola, is`,
  opts: [r`$\dfrac{15}{4}$`, r`$4$`, r`$\dfrac{17}{4}$`, r`$5$`], key: "C",
  sol: r`For $y^2=16x$, $a=4$ and a point is $(4t^2,8t)$ with tangent slope $1/t$. The point $(64,32)$ has $t=4$.

Perpendicular tangents: $\frac1{t_1}\cdot\frac14=-1$, so $t_1=-\frac14$ and $(x_1,y_1)=\left(\frac14,-2\right)$.

The distance to the focus equals the distance to the directrix: $x_1+a=\frac14+4=\frac{17}{4}$. The answer is (C).` },
{ n: 3, pg: 1, ch: "differential-equations", tp: "variable-separable", d: "medium",
  dr: r`The right side factorises into a function of $x$ times a function of $y$; after separating, a quadratic in $y^2$ remains.`,
  stem: r`Let $y:(-\infty,\infty)\to(0,\infty)$ be the solution of the differential equation
$$\frac{dy}{dx}=\frac{e^{5x}y^3+y^3}{e^x+e^xy^4},$$
satisfying $y(0)=\frac1{\sqrt2}$. Then the value of $y(\log_e 2)$ is`,
  opts: [r`$\sqrt{\dfrac{5+\sqrt{35}}{2}}$`, r`$\sqrt{\dfrac{7+\sqrt{53}}{2}}$`, r`$\dfrac{7+\sqrt{53}}{2}$`, r`$\dfrac{5+\sqrt{35}}{2}$`], key: "B",
  sol: r`$\dfrac{dy}{dx}=\dfrac{y^3(e^{5x}+1)}{e^x(1+y^4)}$, so $\left(y^{-3}+y\right)dy=\left(e^{4x}+e^{-x}\right)dx$.

Integrating: $-\dfrac1{2y^2}+\dfrac{y^2}2=\dfrac{e^{4x}}4-e^{-x}+C$. At $x=0$, $y^2=\frac12$: $-1+\frac14=\frac14-1+C$, so $C=0$.

At $x=\log_e2$: right side $=\frac{16}4-\frac12=\frac72$. With $u=y^2$: $\frac u2-\frac1{2u}=\frac72$, i.e. $u^2-7u-1=0$, so $u=\frac{7+\sqrt{53}}2$ (positive root).

$y=\sqrt{\dfrac{7+\sqrt{53}}2}$. The answer is (B).` },
{ n: 4, pg: 2, ch: "definite-integrals", tp: "properties-of-definite-integrals", d: "easy",
  dr: r`Writing $\frac1{3^x+3}=\frac13\left(1-\frac{3^x}{3^x+3}\right)$ turns it into a logarithm that cancels neatly.`,
  stem: r`The value of the definite integral
$$\int_0^2\frac{1}{3^x+3}\,dx$$
is`,
  opts: [r`$\dfrac12$`, r`$\dfrac13$`, r`$\dfrac{\log_e3}{3}$`, r`$\dfrac{\log_e3}{2}$`], key: "B",
  sol: r`$\dfrac1{3^x+3}=\dfrac13\left(1-\dfrac{3^x}{3^x+3}\right)$ and $\displaystyle\int\frac{3^x}{3^x+3}dx=\frac{\log_e(3^x+3)}{\log_e3}$.

$$\int_0^2\frac{dx}{3^x+3}=\frac13\left[2-\frac{\log_e12-\log_e4}{\log_e3}\right]=\frac13(2-1)=\frac13.$$
The answer is (B).` },
{ n: 5, pg: 3, ch: "binomial-theorem", tp: "general-term", d: "medium",
  dr: r`Needs the binomial expansion differentiated term by term, and $f(\pm1)$ from Leibniz's rule on $(x-1)^{10}(x+1)^{10}$.`,
  stem: r`Let $\mathbb R$ denote the set of all real numbers. Consider the polynomial function $f:\mathbb R\to\mathbb R$ defined by
$$f(x)=\frac{d^{10}}{dx^{10}}\left((x^2-1)^{10}\right),\qquad\text{for all } x\in\mathbb R.$$
Here $\frac{d^{10}}{dx^{10}}\left((x^2-1)^{10}\right)$ is the $10^{\text{th}}$ order derivative of the function $(x^2-1)^{10}$.

Then which of the following statements is (are) TRUE?`,
  opts: [r`The coefficient of $x^8$ in the polynomial $f(x)$ is $(-10)\left(\dfrac{18!}{8!}\right)$`, r`The value of $f(1)+f(-1)$ is equal to $10!\,2^{11}$`, r`The degree of the polynomial $f(x)$ is $10$`, r`The constant term of the polynomial $f(x)$ is $-\left(\dfrac{10!}{5!}\right)$`], key: "ABC",
  sol: r`$(x^2-1)^{10}=\sum_{k=0}^{10}\binom{10}{k}(-1)^kx^{20-2k}$, and $\frac{d^{10}}{dx^{10}}x^{m}=\frac{m!}{(m-10)!}x^{m-10}$ for $m\ge10$.

(C) The degree drops from $20$ to $10$. True.

(A) $x^8$ in $f$ comes from $x^{18}$ ($k=1$, coefficient $-10$): $-10\cdot\frac{18!}{8!}$. True.

(D) The constant term comes from $x^{10}$ ($k=5$, coefficient $-\binom{10}5=-252$): $-252\cdot10!$, not $-\frac{10!}{5!}$. False.

(B) Write $(x^2-1)^{10}=(x-1)^{10}(x+1)^{10}$. By Leibniz's rule, at $x=1$ only the term with all ten derivatives on $(x-1)^{10}$ survives: $f(1)=10!\cdot2^{10}$. By symmetry ($f$ is even) $f(-1)=10!\cdot2^{10}$. So $f(1)+f(-1)=10!\,2^{11}$. True.

The answer is (A), (B), (C).` },
{ n: 6, pg: 4, ch: "quadratic-equations", tp: "integer-roots", d: "medium",
  dr: r`Vieta plus the AP condition reduce to $(p-2)(q-2)=3$, which has one admissible solution.`,
  stem: r`Let $a,b,c$ be positive integers in arithmetic progression such that the equation
$$ax^2+bx+c=0$$
has only integer solutions.

Then which of the following statements is (are) TRUE?`,
  opts: [r`$c-b$ is an integer multiple of $a$`, r`Both the roots of the equation $ax^2+bx+c=0$ are odd integers`, r`If $c=15$, then $ab=8$`, r`If $b=8$, then $x=3$ is a root of the equation $ax^2+bx+c=0$`], key: "ABC",
  sol: r`All coefficients are positive, so both roots are negative integers; call them $-p,-q$ with $p,q\ge1$. Then $b=a(p+q)$ and $c=apq$.

$2b=a+c$ gives $2(p+q)=1+pq$, i.e. $(p-2)(q-2)=3$. With $p,q\ge1$ the only solution is $\{p,q\}=\{3,5\}$. So the roots are $-3,-5$, $b=8a$, $c=15a$.

(A) $c-b=7a$. True. (B) $-3$ and $-5$ are odd. True. (C) $c=15\Rightarrow a=1,b=8$, $ab=8$. True. (D) The roots are $-3,-5$, not $3$. False.

The answer is (A), (B), (C).` },
{ n: 7, pg: 4, ch: "three-dimensional-geometry", tp: "lines-and-planes", d: "medium",
  dr: r`Foot of a perpendicular, a section point, then the orthocentre as the intersection of two altitudes.`,
  stem: r`Let $L$ be the straight line joining the points $P(1,2,-1)$ and $Q(2,3,1)$. Let $S$ be the foot of the perpendicular drawn from the point $R(4,-1,5)$ to the line $L$. Another line passing through $R$ intersects $L$ at a point $T$ such that the point $S$ divides the line segment $PT$ internally in the ratio $|PS|:|ST|=1:2$, where $|PS|$ and $|ST|$ are the lengths of the line segments $PS$ and $ST$, respectively.

Then which of the following statements is (are) TRUE?`,
  opts: [r`The orthocentre of the triangle $PRT$ is $\left(\dfrac{23}5,-4,\dfrac{31}5\right)$`, r`The orthocentre of the triangle $PRT$ is $(4,3,5)$`, r`The area of the triangle $PRT$ is $6\sqrt5$`, r`The area of the triangle $PRT$ is $18\sqrt5$`], key: "AD",
  sol: r`$L$: $(1,2,-1)+t(1,1,2)$. $\vec{PR}=(3,-3,6)$, so $t_S=\frac{(3,-3,6)\cdot(1,1,2)}{6}=2$ and $S=(3,4,3)$. $|PS|:|ST|=1:2$ puts $T$ at $t=6$: $T=(7,8,11)$.

Area: base $|PT|=6\sqrt6$, height $|RS|=|(-1,5,-2)|=\sqrt{30}$. Area $=\frac12\cdot6\sqrt6\cdot\sqrt{30}=18\sqrt5$. So (D) is true and (C) false.

Orthocentre: the altitude from $R$ is the line $RS$: $H=(4-u,-1+5u,5-2u)$. It must also satisfy $\vec{PH}\perp\vec{RT}$, with $\vec{RT}=(3,9,6)\parallel(1,3,2)$:
$(3-u)+3(-3+5u)+2(6-2u)=6+10u=0$, so $u=-\frac35$ and $H=\left(\frac{23}5,-4,\frac{31}5\right)$. (A) true, (B) false.

The answer is (A), (D).` },
{ n: 8, pg: 4, ch: "differential-equations", tp: "linear-differential-equations", d: "medium",
  dr: r`A one-line linear equation, then sign of $f'$ and a cubic with two positive roots.`,
  stem: r`Let $y=f(x)$ be the real valued function defined on the interval $(0,\infty)$, satisfying $y(1)=0$ and the differential equation
$$x\frac{dy}{dx}=y-x^3.$$
Then which of the following statements is (are) TRUE?`,
  opts: [r`The function $f$ has a local minimum at $x=\dfrac1{\sqrt3}$`, r`The function $f$ has a local maximum at $x=\dfrac1{\sqrt3}$`, r`The function $f$ is increasing in the interval $(1,2)$`, r`If $g(x)=4x^3-5x^2+\dfrac32x$ for $x>0$, then the number of elements in the set $\{x\in(0,\infty):f(x)=g(x)\}$ is $2$`], key: "BD",
  sol: r`$\dfrac{d}{dx}\left(\dfrac yx\right)=\dfrac{xy'-y}{x^2}=-x$, so $\dfrac yx=-\dfrac{x^2}2+C$; $y(1)=0$ gives $C=\frac12$. Hence $f(x)=\dfrac{x-x^3}{2}$.

$f'(x)=\frac12(1-3x^2)$, zero at $x=\frac1{\sqrt3}$, and $f''=-3x<0$: a local maximum. (B) true, (A) false.

On $(1,2)$, $f'<0$, so $f$ decreases. (C) false.

$f=g$: $\frac x2-\frac{x^3}2=4x^3-5x^2+\frac32x\iff x\left(\frac92x^2-5x+1\right)=0$. For $x>0$: $9x^2-10x+2=0$, $x=\frac{5\pm\sqrt7}{9}$, both positive. Two elements. (D) true.

The answer is (B), (D).` },
{ n: 9, pg: 5, ch: "complex-numbers", tp: "mobius-transformations", d: "hard",
  dr: r`Needs the order of $ST$ as a matrix and the fact that a real Möbius map with positive determinant preserves the upper half-plane.`,
  stem: r`Let $\mathbb R$ denote the set of all real numbers and let $i=\sqrt{-1}$. Consider the matrices
$$S=\begin{bmatrix}0&-1\\1&0\end{bmatrix}\quad\text{and}\quad T=\begin{bmatrix}1&1\\0&1\end{bmatrix}.$$
Let $a,b,c,d$ be real numbers such that
$$ST=\begin{bmatrix}a&b\\c&d\end{bmatrix}.$$
Let
$$H=\{x+iy:\ x,y\in\mathbb R\text{ and }y>0\}.$$
Then which of the following statements is (are) TRUE?`,
  opts: [r`$\dfrac{b+ia}{d+ic}=i$`, r`If $\omega=\dfrac{-1+i\sqrt3}{2}$, then $\dfrac{a\omega+b}{c\omega+d}=\omega$`, r`If $m$ is an integer greater than $2$ such that $(ST)^2=(ST)^m$, then $m$ is an integer multiple of $8$`, r`If $z\in H$, then $\dfrac{az+b}{cz+d}\in H$`], key: "BD",
  sol: r`$ST=\begin{bmatrix}0&-1\\1&1\end{bmatrix}$: $a=0,\ b=-1,\ c=1,\ d=1$, and $ad-bc=1$.

(A) $\dfrac{-1}{1+i}=\dfrac{-1+i}{2}\ne i$. False.

(B) $\dfrac{-1}{\omega+1}=\dfrac{-1}{-\omega^2}=\omega^{-2}=\omega$. True.

(C) The characteristic polynomial of $ST$ is $\lambda^2-\lambda+1$, so $(ST)^2=(ST)-I$, $(ST)^3=-I$ and $(ST)^6=I$, with $6$ the least such power. $(ST)^m=(ST)^2\iff 6\mid m-2$, e.g. $m=14$, which is not a multiple of $8$. False.

(D) For real $a,b,c,d$, $\operatorname{Im}\dfrac{az+b}{cz+d}=\dfrac{(ad-bc)\operatorname{Im}z}{|cz+d|^2}=\dfrac{\operatorname{Im}z}{|z+1|^2}>0$. True.

The answer is (B), (D).` },
{ n: 10, pg: 6, ch: "functions", tp: "counting-functions", d: "medium",
  dr: r`The key step is seeing that the existence of $g$ forces $f$ to be one-one; then inclusion-exclusion.`,
  stem: r`Let $\mathbb N$ denote the set of all positive integers. Consider the sets
$$A=\{1,2,3,4,5\}\quad\text{and}\quad B=\{1,2,3,4,5,6,7\}.$$
Let $S$ be the set of all functions $f:A\to B$ such that $f(2)\ne2$ and $f(4)\ne4$. Consider the set
$$T=\{f\in S:\ \text{there exists a function } g:B\to\mathbb N \text{ such that } g(f(x))=2x\text{ for all }x\in A\}.$$
Then the number of elements in the set $T$ is ______.`,
  key: "[1860]", acc: [1860],
  sol: r`If $f(x_1)=f(x_2)$ then $2x_1=g(f(x_1))=g(f(x_2))=2x_2$, so $f$ must be one-one; conversely every one-one $f$ has such a $g$ (send $f(x)\mapsto2x$, anything elsewhere). So $T$ is the set of one-one $f$ with $f(2)\ne2$, $f(4)\ne4$.

One-one maps $A\to B$: $7\cdot6\cdot5\cdot4\cdot3=2520$. With $f(2)=2$: $6\cdot5\cdot4\cdot3=360$; same for $f(4)=4$; with both: $5\cdot4\cdot3=60$.

$|T|=2520-360-360+60=1860$.` },
{ n: 11, pg: 6, ch: "probability", tp: "probability-distributions", d: "easy",
  dr: r`Hypergeometric counts for six cases and a weighted mean.`,
  stem: r`A bookshelf contains 6 distinct books of Mathematics and 5 distinct books of Physics. From these 11 books, 6 books are chosen at random. Let $X$ be the absolute value of the difference between the number of Mathematics books chosen and the number of Physics books chosen. If $\alpha$ is the mean of the random variable $X$, then the value of $77\alpha$ is ______.`,
  key: "[99 to 101]", range: [99, 101],
  sol: r`With $m$ Mathematics books, $X=|2m-6|$, $m=1,\dots,6$, and the number of selections is $\binom6m\binom5{6-m}$:

| $m$ | 1 | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|---|
| ways | 6 | 75 | 200 | 150 | 30 | 1 |
| $X$ | 4 | 2 | 0 | 2 | 4 | 6 |

Total $462=\binom{11}6$. $\sum X\cdot\text{ways}=24+150+0+300+120+6=600$.

$\alpha=\frac{600}{462}=\frac{100}{77}$, so $77\alpha=100$.` },
{ n: 12, pg: 6, ch: "statistics", tp: "mean-and-variance", d: "easy",
  dr: r`Sum and sum of squares of the last two observations give a quadratic.`,
  stem: r`Consider a data consisting of 10 observations $x_1,x_2,\dots,x_{10}$, whose mean is $5$ and variance is $7$. If the mean and the variance of the first $8$ observations $x_1,x_2,\dots,x_8$ are $4$ and $3.5$, respectively, and $x_9<x_{10}$, then the value of $3x_9+2x_{10}$ is ______.`,
  key: "[44]", acc: [44],
  sol: r`All ten: $\sum x=50$, $\sum x^2=10(7+25)=320$. First eight: $\sum x=32$, $\sum x^2=8(3.5+16)=156$.

So $x_9+x_{10}=18$ and $x_9^2+x_{10}^2=164$, giving $x_9x_{10}=\frac{324-164}2=80$. The roots of $t^2-18t+80=0$ are $8,10$; with $x_9<x_{10}$, $x_9=8$, $x_{10}=10$.

$3x_9+2x_{10}=24+20=44$.` },
{ n: 13, pg: 7, ch: "conic-sections", tp: "hyperbola", d: "medium",
  dr: r`Build the hyperbola from the ellipse's foci and eccentricity, then solve a quadratic in $y$ with surds.`,
  stem: r`Consider the ellipse $E$ given by $\dfrac{x^2}{18}+\dfrac{y^2}{12}=1$. Let $H$ be the hyperbola whose eccentricity is the reciprocal of the eccentricity of $E$ and whose foci are the same as that of $E$. Let $P$ and $Q$ be the points of intersection of $H$ and the parabola $\sqrt5\,y=x^2$ in the first quadrant. Let $d$ be the distance between $P$ and $Q$.

If $a$ and $b$ are the integers such that $d^2=a+b\sqrt5$, then the value of $a-b$ is ______.`,
  key: "[18]", acc: [18],
  sol: r`For $E$: $e^2=1-\frac{12}{18}=\frac13$, foci $(\pm\sqrt6,0)$.

$H$: $e=\sqrt3$ and $Ae=\sqrt6$, so $A^2=2$ and $B^2=A^2(e^2-1)=4$: $\dfrac{x^2}2-\dfrac{y^2}4=1$.

Substituting $x^2=\sqrt5y$: $\frac{\sqrt5y}2-\frac{y^2}4=1\iff y^2-2\sqrt5y+4=0$, so $y=\sqrt5\pm1$ and $x^2=5\pm\sqrt5$.

$d^2=(x_1-x_2)^2+(y_1-y_2)^2=\left(10-2\sqrt{20}\right)+4=14-4\sqrt5$.

$a=14$, $b=-4$, $a-b=18$.` },
{ n: 14, pg: 7, ch: "limits-continuity-differentiability", tp: "continuity", d: "hard",
  dr: r`Count the jumps of $[x^3]$ and of $\{x\}$, then remove the points where the other factor vanishes.`,
  stem: r`For a real number $\alpha$, let $[\alpha]$ denote the greatest integer less than or equal to $\alpha$. For a finite set $S$, let $|S|$ denote the number of elements in the set $S$.

Consider the functions $f:(-3,3)\to(-\infty,\infty)$ and $g:(-3,3)\to(-\infty,\infty)$ defined by
$$f(x)=[x^3]\log_e\left(1+\sin^2\left(\pi(x-[x])\right)\right)$$
and
$$g(x)=x^3\sin^2\left(\pi\log_e(1+x-[x])\right).$$
Let
$$A=\{x\in(-3,3):\ f\text{ is discontinuous at }x\}$$
and
$$B=\{x\in(-3,3):\ g\text{ is discontinuous at }x\}.$$
Then the value of $|A|+2|B|-|A\cap B|$ is ______.`,
  key: "[56]", acc: [56],
  sol: r`$f$: $\sin^2(\pi(x-[x]))=\sin^2(\pi x)$, so $h(x)=\log_e(1+\sin^2\pi x)$ is continuous and vanishes exactly at integers. $[x^3]$ jumps where $x^3\in\{-26,\dots,26\}$: $53$ points. At such a point $f$ is discontinuous unless $h=0$ there, i.e. unless $x$ is an integer. The integers with $x^3$ an integer in range are $-2,-1,0,1,2$. So $|A|=53-5=48$.

$g$: $x-[x]$ jumps only at integers $n$, from $1^-$ to $0$, so $\sin^2(\pi\log_e(1+\{x\}))$ goes from $\sin^2(\pi\log_e2)\ne0$ to $0$. Then $g$ jumps unless $n^3=0$. Integers in $(-3,3)$ other than $0$: $\pm1,\pm2$, so $|B|=4$.

$A$ has no integers, so $A\cap B=\varnothing$.

$|A|+2|B|-|A\cap B|=48+8-0=56$.` },
{ n: 15, pg: 8, ch: "trigonometric-functions", tp: "trigonometric-equations", d: "easy",
  dr: r`Cancel $e^{-x}$ and count solutions of $\sin x+\cos x=1$ over five periods, endpoints included.`,
  para: P1516,
  stem: r`The value of $n$ is ______.`,
  key: "[11]", acc: [11],
  sol: r`$e^{-x}>0$, so the curves meet where $\sin x+\cos x=1$, i.e. $\sin\left(x+\frac\pi4\right)=\frac1{\sqrt2}$: $x=2k\pi$ or $x=\frac\pi2+2k\pi$.

In $[0,10\pi]$: $x=0,2\pi,\dots,10\pi$ (6 values) and $x=\frac\pi2,\frac{5\pi}2,\dots,\frac{17\pi}2$ (5 values). $n=11$.` },
{ n: 16, pg: 8, ch: "area-under-curves", tp: "area-between-curves", d: "medium",
  dr: r`The antiderivative $e^{-x}(1-\cos x)$ handles all pieces, but the sign changes between the intersection points must be tracked.`,
  para: P1516,
  stem: r`Let $\beta$ be the area of the region enclosed between the curves $C_1$, $C_2$, and the lines $x=\alpha_1$ and $x=\alpha_4$. Then the value of
$$-\frac1\pi\log_e\left(\beta-2e^{-\frac\pi2}\right)$$
is ______.`,
  key: "[2.4 to 2.6]", range: [2.4, 2.6],
  sol: r`$\alpha_1=0,\ \alpha_2=\frac\pi2,\ \alpha_3=2\pi,\ \alpha_4=\frac{5\pi}2$.

Since $\frac{d}{dx}\left(-e^{-x}\cos x\right)=e^{-x}(\sin x+\cos x)$, an antiderivative of $e^{-x}(\sin x+\cos x-1)$ is $F(x)=e^{-x}(1-\cos x)$.

$\sin x+\cos x-1$ is $\ge0$ on $[0,\frac\pi2]$, $\le0$ on $[\frac\pi2,2\pi]$ and $\ge0$ on $[2\pi,\frac{5\pi}2]$. With $F(0)=F(2\pi)=0$, $F(\frac\pi2)=e^{-\pi/2}$, $F(\frac{5\pi}2)=e^{-5\pi/2}$:
$$\beta=e^{-\pi/2}+e^{-\pi/2}+e^{-5\pi/2}.$$
So $\beta-2e^{-\pi/2}=e^{-5\pi/2}$ and $-\frac1\pi\log_e\left(e^{-5\pi/2}\right)=\frac52=2.5$.` },
{ n: 17, pg: 9, ch: "conic-sections", tp: "ellipse", d: "easy",
  dr: r`Intersection point by symmetry, two implicit slopes, angle formula.`,
  para: P1718,
  stem: r`Let $P$ be the point in the first quadrant where the given ellipses intersect. If $\theta$ is the acute angle between the tangents to the given ellipses at the point $P$, then the value of $4\tan\theta$ is ______.`,
  key: "[7.4 to 7.6]", range: [7.4, 7.6],
  sol: r`Subtracting the equations gives $x^2=y^2$, so $P=\left(\frac1{\sqrt5},\frac1{\sqrt5}\right)$.

Slopes at $P$: for $x^2+4y^2=1$, $y'=-\frac{x}{4y}=-\frac14$; for $4x^2+y^2=1$, $y'=-\frac{4x}{y}=-4$.

$\tan\theta=\left|\dfrac{-4+\frac14}{1+1}\right|=\dfrac{15}8$, so $4\tan\theta=7.5$.` },
{ n: 18, pg: 9, ch: "area-under-curves", tp: "area-between-curves", d: "medium",
  dr: r`Eightfold symmetry and a polar-form integral give $\alpha=2\tan^{-1}\frac12$.`,
  para: P1718,
  stem: r`If $\alpha$ is the area of the common region that lies inside both the given ellipses, then the value of $\cot\alpha$ is ______.`,
  key: "[0.74 to 0.76]", range: [0.74, 0.76],
  sol: r`The common region is symmetric about both axes and the lines $y=\pm x$; take the part with $0\le\theta\le\frac\pi4$. There the inner boundary is $4x^2+y^2=1$ (it meets the $x$-axis at $\frac12$), i.e. $r^2=\dfrac1{4\cos^2\theta+\sin^2\theta}$.

$$\frac12\int_0^{\pi/4}\frac{d\theta}{4\cos^2\theta+\sin^2\theta}=\frac12\int_0^{\pi/4}\frac{\sec^2\theta\,d\theta}{4+\tan^2\theta}=\frac14\tan^{-1}\frac12.$$
So $\alpha=8\cdot\frac14\tan^{-1}\frac12=2\tan^{-1}\frac12$, $\tan\alpha=\dfrac{1}{1-\frac14}=\dfrac43$ and $\cot\alpha=0.75$.` },
];

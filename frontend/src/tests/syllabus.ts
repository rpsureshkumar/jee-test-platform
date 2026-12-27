// Chapter slugs mirror question-bank/templates/syllabus-chapters.yaml, which the question import validates against.
export const SYLLABUS: Record<string, string[]> = {
  Physics: [
    "electromagnetic-induction", "gravitation", "modern-physics", "magnetic-effects-of-current", "electrostatics",
    "fluid-mechanics", "units-and-measurements", "kinematics", "ray-optics", "wave-optics", "oscillations", "waves",
    "thermal-properties-of-matter", "rotational-motion", "thermodynamics", "capacitance", "alternating-current",
    "work-energy-and-power", "laws-of-motion", "electromagnetic-waves",
  ],
  Chemistry: [
    "atomic-structure", "solid-state", "biomolecules", "p-block-elements", "electrochemistry",
    "aldehydes-ketones-carboxylic-acids", "surface-chemistry", "solutions", "nuclear-chemistry",
    "coordination-compounds", "alcohols-phenols-ethers", "states-of-matter", "chemical-bonding", "thermodynamics",
    "chemical-kinetics", "d-and-f-block-elements", "organic-chemistry-basic-principles", "hydrocarbons",
    "haloalkanes-and-haloarenes",
    "equilibrium", "polymers", "qualitative-analysis", "amines", "practical-organic-chemistry",
  ],
  Mathematics: [
    "inverse-trigonometric-functions", "area-under-curves", "limits-continuity-differentiability", "functions",
    "three-dimensional-geometry", "conic-sections", "probability", "vector-algebra", "definite-integrals",
    "sets-and-relations", "differential-equations", "trigonometric-functions", "matrices-and-determinants",
    "logarithms", "complex-numbers", "permutations-and-combinations", "circles", "application-of-derivatives",
    "sequences-and-series", "statistics", "binomial-theorem",
  ],
};

export function chapterLabel(slug: string): string {
  const text = slug.replace(/-/g, " ");
  return text.charAt(0).toUpperCase() + text.slice(1);
}

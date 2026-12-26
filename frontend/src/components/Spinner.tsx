interface SpinnerProps {
  label?: string;
  large?: boolean;
}

export function Spinner({ label = "Loading", large = false }: SpinnerProps) {
  return <span className={`spinner${large ? " lg" : ""}`} role="status" aria-label={label} />;
}

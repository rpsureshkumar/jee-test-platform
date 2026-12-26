import { MathText } from "./components/MathText";
import "./styles/tokens.css";
import "./styles/base.css";

export function App() {
  return (
    <main className="page">
      <h1>JEE Test Platform</h1>
      <p>
        Practice timed tests. Example: <MathText tex="E = mc^2" />
      </p>
    </main>
  );
}

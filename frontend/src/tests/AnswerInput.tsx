import { Delete } from "lucide-react";
import type { AttemptQuestion } from "../api/attempts";
import { Button } from "../components/Button";
import { RichText } from "../components/RichText";
import type { Answer } from "./testSession";

const NUMBER_FORMAT = /^-?\d*\.?\d*$/;
const KEYS = ["7", "8", "9", "4", "5", "6", "1", "2", "3", "0", ".", "-"];

interface AnswerInputProps {
  question: AttemptQuestion;
  value: Answer | null;
  onChange: (value: Answer | null) => void;
}

function NumberAnswer({ question, value, onChange }: AnswerInputProps) {
  const text = typeof value === "string" ? value : "";
  const set = (next: string) => NUMBER_FORMAT.test(next) && onChange(next);
  return (
    <div className="number-answer">
      <label htmlFor={`answer-${question.id}`}>Your answer</label>
      <input
        id={`answer-${question.id}`}
        className="number-box"
        inputMode="decimal"
        autoComplete="off"
        value={text}
        onChange={(e) => set(e.target.value)}
      />
      <div className="keypad" role="group" aria-label="Number keypad">
        {KEYS.map((key) => (
          <Button key={key} onClick={() => set(text + key)}>{key}</Button>
        ))}
        <Button icon={<Delete size={16} />} onClick={() => set(text.slice(0, -1))} aria-label="Backspace" />
        <Button onClick={() => onChange("")}>Clear</Button>
      </div>
    </div>
  );
}

function ChoiceAnswer({ question, value, onChange }: AnswerInputProps) {
  const multiple = question.type.toLowerCase().includes("multi");
  const chosen = Array.isArray(value) ? value : typeof value === "string" && value ? [value] : [];
  const toggle = (key: string) => {
    if (!multiple) return onChange([key]);
    onChange(chosen.includes(key) ? chosen.filter((k) => k !== key) : [...chosen, key]);
  };
  return (
    <fieldset className="choices">
      <legend>{multiple ? "Choose all that apply" : "Choose one answer"}</legend>
      {(question.options ?? []).map((option) => (
        <label key={option.key} className="choice">
          <input
            type={multiple ? "checkbox" : "radio"}
            name={`answer-${question.id}`}
            checked={chosen.includes(option.key)}
            onChange={() => toggle(option.key)}
          />
          <strong>{option.key}</strong>
          <RichText text={option.text} />
        </label>
      ))}
    </fieldset>
  );
}

export function AnswerInput(props: AnswerInputProps) {
  return props.question.type.toLowerCase().startsWith("num") ? <NumberAnswer {...props} /> : <ChoiceAnswer {...props} />;
}

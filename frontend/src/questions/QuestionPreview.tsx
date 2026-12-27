import { useEffect, useState } from "react";
import { BookOpen } from "lucide-react";
import { Button } from "../components/Button";
import { EmptyState } from "../components/EmptyState";
import { RichText } from "../components/RichText";
import { Skeleton } from "../components/Skeleton";
import { questionsApi } from "../api/questions";
import type { QuestionAnswer, QuestionDetail } from "../api/questions";

function answerText(answer: QuestionAnswer, type: string): string {
  if (type === "numerical") {
    const values = answer.accepted.join(", ");
    return answer.range ? `${values} (accepted from ${answer.range.min} to ${answer.range.max})` : values;
  }
  return answer.accepted.map((keys) => (Array.isArray(keys) ? keys.join(", ") : keys)).join(" or ");
}

export function QuestionPreview({ id }: { id: number }) {
  const [detail, setDetail] = useState<QuestionDetail | null>(null);
  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    setDetail(null);
    setFailed(false);
    questionsApi.detail(id).then(
      (result) => active && setDetail(result),
      () => active && setFailed(true),
    );
    return () => {
      active = false;
    };
  }, [id, attempt]);

  if (failed) {
    return (
      <EmptyState
        icon={<BookOpen size={24} />}
        title="This question could not be loaded"
        description="Check your connection and try again."
        action={<Button onClick={() => setAttempt((n) => n + 1)}>Try again</Button>}
      />
    );
  }
  if (!detail) return <Skeleton lines={6} />;

  return (
    <article className="question-preview" aria-label={`Question ${detail.questionId}`}>
      <h3>{detail.questionId}</h3>
      <p className="question-meta">
        {detail.subject} · {detail.chapter} · {detail.topic}
        {detail.year ? ` · ${detail.exam} ${detail.year}` : ""}
      </p>
      <h4>Question</h4>
      <RichText text={detail.stem} />
      {detail.media.map((item) => (
        <img key={item.url} className="question-image" src={item.url} alt={item.altText} />
      ))}
      {detail.options && (
        <>
          <h4>Options</h4>
          <ul className="question-options">
            {detail.options.map((option) => (
              <li key={option.key}>
                <strong>{option.key}</strong>
                <RichText text={option.text} />
              </li>
            ))}
          </ul>
        </>
      )}
      <h4>Answer</h4>
      <p>{answerText(detail.answer, detail.type)}</p>
      <h4>Solution</h4>
      <RichText text={detail.solution} />
    </article>
  );
}

import { useState } from "react";
import type { FormEvent } from "react";
import { Button } from "../components/Button";
import { Dialog } from "../components/Dialog";
import { Select } from "../components/Select";
import { TextField } from "../components/TextField";
import { studentsApi } from "../api/students";
import type { Student, StudentInput, TargetExam } from "../api/students";
import { toFormErrors } from "./errors";
import type { FormErrors } from "./errors";

const EXAMS = [
  { value: "MAIN", label: "JEE Main" },
  { value: "ADVANCED", label: "JEE Advanced" },
  { value: "BOTH", label: "Both" },
];

interface Props {
  student: Student | null;
  onClose: () => void;
  onSaved: (student: Student, temporaryPassword?: string) => void;
}

/** Add form when `student` is null, edit form otherwise. Mount it only while open so the fields start fresh. */
export function StudentDialog({ student, onClose, onSaved }: Props) {
  const [saving, setSaving] = useState(false);
  const [errors, setErrors] = useState<FormErrors>({ fields: {} });
  const [exam, setExam] = useState<TargetExam>(student?.targetExam ?? "MAIN");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) return;
    const data = new FormData(event.currentTarget);
    const text = (name: string) => String(data.get(name) ?? "").trim();
    const input: StudentInput = {
      displayName: text("displayName"),
      email: text("email"),
      targetExam: exam,
      targetYear: Number(text("targetYear")),
      parentName: text("parentName"),
      parentEmail: text("parentEmail"),
      parentPhone: text("parentPhone") || undefined,
    };
    setSaving(true);
    setErrors({ fields: {} });
    try {
      if (student) {
        onSaved(await studentsApi.update(student.id, input));
      } else {
        const created = await studentsApi.add(input);
        onSaved(created.student, created.temporaryPassword);
      }
    } catch (error) {
      setErrors(toFormErrors(error));
      setSaving(false);
    }
  }

  const f = errors.fields;
  return (
    <Dialog
      open
      title={student ? "Edit student" : "Add student"}
      onClose={onClose}
      actions={
        <>
          <Button onClick={onClose} disabled={saving}>Cancel</Button>
          <Button variant="primary" type="submit" form="student-form" loading={saving}>
            {student ? "Save changes" : "Add student"}
          </Button>
        </>
      }
    >
      <form id="student-form" onSubmit={submit} noValidate className="form-stack">
        {errors.general && <p role="alert" className="field-error">{errors.general}</p>}
        <TextField label="Name" name="displayName" defaultValue={student?.displayName} error={f.displayName} required />
        <TextField label="Email" name="email" type="email" defaultValue={student?.email} error={f.email} required />
        <Select label="Target exam" name="targetExam" value={exam} onChange={(e) => setExam(e.target.value as TargetExam)} options={EXAMS} error={f.targetExam} />
        <TextField label="Target year" name="targetYear" type="number" inputMode="numeric" defaultValue={student?.targetYear ?? new Date().getFullYear() + 1} error={f.targetYear} required />
        <TextField label="Parent name" name="parentName" defaultValue={student?.parentName} error={f.parentName} required />
        <TextField label="Parent email" name="parentEmail" type="email" defaultValue={student?.parentEmail} error={f.parentEmail} required />
        <TextField label="Parent phone (optional)" name="parentPhone" type="tel" defaultValue={student?.parentPhone ?? ""} error={f.parentPhone} />
      </form>
    </Dialog>
  );
}

import { useState } from "react";
import { Copy } from "lucide-react";
import { Button } from "../components/Button";
import { Dialog } from "../components/Dialog";
import { useToast } from "../components/Toast";

interface Props {
  studentName: string;
  password: string;
  onClose: () => void;
}

export function TemporaryPasswordDialog({ studentName, password, onClose }: Props) {
  const toast = useToast();
  const [copying, setCopying] = useState(false);

  async function copy() {
    setCopying(true);
    try {
      await navigator.clipboard.writeText(password);
      toast("Password copied");
    } catch {
      toast("Could not copy. Select the password and copy it by hand.", "error");
    } finally {
      setCopying(false);
    }
  }

  return (
    <Dialog
      open
      title="Temporary password"
      onClose={onClose}
      actions={<Button variant="primary" onClick={onClose}>Done</Button>}
    >
      <p>Give this password to {studentName}. It is shown only once, and they must change it when they sign in.</p>
      <p><code className="secret">{password}</code></p>
      <Button icon={<Copy size={16} aria-hidden="true" />} onClick={copy} loading={copying}>Copy password</Button>
    </Dialog>
  );
}

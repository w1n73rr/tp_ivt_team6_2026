"""Safety checks: fresh independent credentials and preservation of existing files."""
import importlib.util
from pathlib import Path
import re
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location("init_local_env", ROOT / "deploy/scripts/init-local-env.py")
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)


class LocalEnvironmentTest(unittest.TestCase):
    def test_creates_independent_credentials_and_preserves_other_settings(self):
        with tempfile.TemporaryDirectory() as directory:
            outputs = [Path(directory) / name for name in ("first.env", "second.env")]
            for output in outputs:
                MODULE.create_env(ROOT / ".env.example", output)
            values = []
            for output in outputs:
                text = output.read_text(encoding="utf-8")
                for key in MODULE.REQUIRED:
                    match = re.search(rf"^{key}=([0-9a-f]{{64}})$", text, re.MULTILINE)
                    self.assertIsNotNone(match, key)
                    values.append(match.group(1))
                self.assertIn("CLOUDRU_API_KEY=\n", text)
                self.assertIn("POSTGRES_DB=study_assistant_db\n", text)
            self.assertEqual(len(values), len(set(values)))

    def test_refuses_to_change_existing_file(self):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / ".env"
            original = b"existing credentials must remain unchanged\n"
            output.write_bytes(original)
            with self.assertRaises(FileExistsError):
                MODULE.create_env(ROOT / ".env.example", output)
            self.assertEqual(output.read_bytes(), original)

    def test_invalid_template_does_not_create_output(self):
        with tempfile.TemporaryDirectory() as directory:
            template = Path(directory) / "example"
            template.write_text("JWT_SECRET=\n", encoding="utf-8")
            output = Path(directory) / ".env"
            with self.assertRaises(ValueError):
                MODULE.create_env(template, output)
            self.assertFalse(output.exists())


if __name__ == "__main__":
    unittest.main()

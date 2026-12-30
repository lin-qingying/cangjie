"""发布前后的失败边界：不可变版本、完整上传与完成标记。"""
import hashlib
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
import urllib.error

import intellij_platform_release as release


class IdePlatformReleaseTest(unittest.TestCase):
    def contract(self):
        values = {"schemaVersion": "1", "platform": "262", "version": "1.1.1-ij262", "artifacts": ",".join(sorted(release.ARTIFACTS))}
        values.update({f"artifact.{artifact}.sha256": hashlib.sha256(artifact.encode()).hexdigest() for artifact in release.ARTIFACTS})
        return "\n".join(f"{key}={value}" for key, value in values.items())

    def remote(self, repository, relative, method="GET"):
        artifact = relative.split("/")[-3]
        if relative.endswith(".jar"):
            return artifact.encode()
        return (f'<project xmlns="http://maven.apache.org/POM/4.0.0"><groupId>org.cangnova.cangjie</groupId>'
                f'<artifactId>{artifact}</artifactId><version>1.1.1-ij262</version></project>').encode()

    def test_rejects_snapshot_and_wrong_branch(self):
        for version in ("dev-SNAPSHOT", "1.1.1-ij261"):
            with self.assertRaises(ValueError):
                release.validate_version(version, "262")

    def test_rejects_existing_partial_upload(self):
        with patch.object(release, "request", return_value=b""):
            with self.assertRaisesRegex(ValueError, "已部分上传"):
                release.preflight("https://example.invalid", "1.1.1-ij262", "262")

    def test_absent_coordinates_pass(self):
        error = urllib.error.HTTPError("https://example.invalid", 404, "missing", {}, None)
        with patch.object(release, "request", side_effect=error):
            release.preflight("https://example.invalid", "1.1.1-ij262", "262")

    def test_auth_failure_is_not_treated_as_absence(self):
        error = urllib.error.HTTPError("https://example.invalid", 403, "forbidden", {}, None)
        with patch.object(release, "request", side_effect=error):
            with self.assertRaises(urllib.error.HTTPError):
                release.preflight("https://example.invalid", "1.1.1-ij262", "262")

    def test_complete_upload_creates_receipt(self):
        with tempfile.TemporaryDirectory() as directory:
            contract, receipt = Path(directory) / "contract.properties", Path(directory) / "receipt.properties"
            contract.write_text(self.contract(), encoding="utf-8")
            with patch.object(release, "request", side_effect=self.remote):
                release.verify_repository("https://example.invalid", contract, receipt)
            self.assertEqual(release.properties(receipt.read_text())["contractSha256"], hashlib.sha256(contract.read_bytes()).hexdigest())

    def test_corrupt_upload_never_creates_receipt(self):
        with tempfile.TemporaryDirectory() as directory:
            contract, receipt = Path(directory) / "contract.properties", Path(directory) / "receipt.properties"
            contract.write_text(self.contract(), encoding="utf-8")
            with patch.object(release, "request", return_value=b"corrupt"):
                with self.assertRaises(ValueError):
                    release.verify_repository("https://example.invalid", contract, receipt)
            self.assertFalse(receipt.exists())

    def test_duplicate_contract_keys_are_rejected(self):
        with self.assertRaises(ValueError):
            release.properties("version=old\nversion=new")


if __name__ == "__main__":
    unittest.main()

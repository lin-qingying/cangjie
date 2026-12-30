#!/usr/bin/env python3
"""Unit checks for PR SDK boundary selection without installing SDK archives."""

import unittest
from pathlib import PureWindowsPath
from unittest.mock import patch

import resolve_sdk_test_matrix as resolver


def candidates():
    return [
        {"version": "1.0.0", "cjcVersion": "1.2.0"},
        {"version": "1.1.0", "cjcVersion": "1.0.3"},
        {"version": "1.2.0", "cjcVersion": "1.0.6"},
        {"version": "1.3.0", "cjcVersion": "1.1.0"},
        {"version": "1.4.0", "cjcVersion": "1.1.1"},
        {"version": "1.5.0", "cjcVersion": "1.3.0"},
    ]


class SdkVersionBoundarySelectionTest(unittest.TestCase):
    def selected_versions(self, rule):
        selected = resolver.select_pr_versions(candidates(), [rule], "cjo-binary")
        return {sdk["version"] for sdk in selected}

    def test_windows_fixture_identity_uses_canonical_separators(self):
        root = PureWindowsPath("D:/build/worktree")
        fixture = root / "cfir/analysis-tests/testData/versioned.cj"
        with patch.object(resolver, "ROOT", root):
            for expression in (">=1.1.0", "[1.0.0,1.2.0]"):
                rule = resolver.parse_rule(expression, "SDK_VERSION", fixture)
                self.assertEqual("cfir/analysis-tests/testData/versioned.cj", rule.file)

    def test_cjc_axis_selects_by_mapped_compiler_version(self):
        rule = resolver.Rule("CJC_VERSION", ">=", "1.1.0", None, False, "fixture.cj")

        self.assertEqual({"1.0.0", "1.2.0", "1.3.0", "1.5.0"}, self.selected_versions(rule))

    def test_sdk_axis_selects_by_release_version(self):
        rule = resolver.Rule("SDK_VERSION", ">=", "1.1.0", None, False, "fixture.cj")

        self.assertEqual({"1.0.0", "1.1.0", "1.5.0"}, self.selected_versions(rule))

    def test_exact_rule_includes_target_and_neighbors(self):
        rule = resolver.Rule("CJC_VERSION", "=", "1.1.0", "1.1.0", True, "fixture.cj")

        selected = self.selected_versions(rule)

        self.assertTrue({"1.2.0", "1.3.0", "1.4.0"}.issubset(selected))
        self.assertNotIn("1.1.0", selected)

    def test_uncovered_boundary_names_fixture_axis_and_side(self):
        rule = resolver.Rule("CJC_VERSION", ">=", "1.4.0", None, False, "fixtures/versioned.cj")

        with self.assertRaisesRegex(
            resolver.MatrixError,
            r"fixtures/versioned\.cj: suite 'cjo-binary' cannot cover CJC_VERSION boundary 1\.4\.0; no supported SDK is at/above the boundary",
        ):
            self.selected_versions(rule)


if __name__ == "__main__":
    unittest.main()

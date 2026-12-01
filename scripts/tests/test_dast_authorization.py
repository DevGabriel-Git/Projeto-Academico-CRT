import importlib.util
from pathlib import Path
from types import SimpleNamespace
import sys
import unittest
from unittest.mock import Mock, patch

spec = importlib.util.spec_from_file_location(
    "authorization_probe", Path(__file__).resolve().parents[1] / "dast_authorization_probe.py"
)
probe_module = importlib.util.module_from_spec(spec)
with patch.dict(sys.modules, {"requests": SimpleNamespace(Session=Mock())}):
    spec.loader.exec_module(probe_module)


class BrokerAuthorizationTest(unittest.TestCase):
    def check_ownership(self, delete_status):
        tokens = {"USER_A": "identity-a", "USER_B": "identity-b", "ADMIN": "identity-admin"}
        holdings = {
            "USER_A": {"id": 1, "corretora": {"id": 10}, "acao": {"id": 11}},
            "USER_B": {"id": 2, "corretora": {"id": 20}, "acao": {"id": 21}},
        }
        probe = probe_module.Probe()

        def call(path, token=None, **options):
            if options.get("method") == "DELETE":
                return delete_status, None
            if path == "/carteira":
                return 200, []
            if path == "/corretoras/20" and token == tokens["USER_B"]:
                return 200, holdings["USER_B"]["corretora"]
            return 404, None

        probe.call = Mock(side_effect=call)
        probe_module.ownership_checks(probe, tokens, holdings)
        return probe, tokens

    def test_users_cannot_delete_even_their_legacy_broker(self):
        probe, tokens = self.check_ownership(403)
        self.assertTrue(probe.checks["user_delete_403"])
        probe.call.assert_any_call("/corretoras/20", tokens["USER_A"], method="DELETE")
        probe.call.assert_any_call("/corretoras/20", tokens["USER_B"], method="DELETE")

    def test_gate_rejects_successful_user_deletion(self):
        with self.assertRaises(probe_module.CheckFailure) as failure:
            self.check_ownership(200)
        self.assertEqual(failure.exception.check_name, "user_delete_403")

    def test_old_not_found_response_does_not_satisfy_admin_only_rule(self):
        with self.assertRaises(probe_module.CheckFailure):
            self.check_ownership(404)


if __name__ == "__main__":
    unittest.main()

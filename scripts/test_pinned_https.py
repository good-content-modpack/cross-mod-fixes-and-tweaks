from email.message import Message
import io
import unittest
from unittest.mock import patch
from urllib.request import HTTPSHandler, HTTPHandler, ProxyHandler, Request, build_opener
from urllib.response import addinfourl

import pinned_https as https


class RedirectTests(unittest.TestCase):
    def route(self, redirects):
        class ScriptedTransport(HTTPSHandler):
            def https_open(self, request):
                visited.append(request.full_url)
                target = redirects.get(request.full_url)
                headers = Message()
                if target:
                    headers['Location'] = target
                response = addinfourl(io.BytesIO(b'fixture'), headers, request.full_url, 302 if target else 200)
                response.msg = 'fixture'
                return response

        class DisallowPlainHttp(HTTPHandler):
            def http_open(self, request):
                raise AssertionError(f'unreviewed plain HTTP transport reached: {request.full_url}')

        visited = []
        replacement = lambda handler: build_opener(ProxyHandler({}), ScriptedTransport(), DisallowPlainHttp(), handler)
        return visited, patch.object(https, 'build_opener', side_effect=replacement)

    def test_valid_hops_including_relative_redirect(self):
        start = 'https://mediafilez.forgecdn.net/files/a'
        second = 'https://mediafilez.forgecdn.net/files/b'
        third = 'https://media.forgecdn.net/files/c'
        visited, mocked = self.route({start: '/files/b', second: third})
        with mocked, https.open_pinned_https(Request(start), timeout=1) as response:
            self.assertEqual(b'fixture', response.read())
        self.assertEqual([start, second, third], visited)

    def test_bad_intermediate_hop_is_not_requested_even_with_reviewed_final_url(self):
        start = 'https://mediafilez.forgecdn.net/files/a'
        next_hop = 'https://media.forgecdn.net/files/b'
        for bad in ('https://unreviewed.example/files/c', 'https://media.forgecdn.net:8443/files/c',
                    'http://media.forgecdn.net/files/c', 'https://name:pass@media.forgecdn.net/files/c'):
            with self.subTest(bad=bad):
                visited, mocked = self.route({start: next_hop, next_hop: bad, bad: start})
                with mocked, self.assertRaisesRegex(OSError, 'Unreviewed Forge CDN redirect'):
                    https.open_pinned_https(Request(start), timeout=1)
                self.assertEqual([start, next_hop], visited)

    def test_bad_initial_origin_never_creates_a_transport(self):
        with patch.object(https, 'build_opener') as opener:
            with self.assertRaisesRegex(OSError, 'Unreviewed Forge CDN download'):
                https.open_pinned_https(Request('https://unreviewed.example/files/a'), timeout=1)
            opener.assert_not_called()

    def test_edge_cdn_requires_explicit_existing_interface_allowance(self):
        edge = 'https://edge.forgecdn.net/files/a'
        self.assertFalse(https.valid_origin(edge))
        self.assertTrue(https.valid_origin(edge, https.FORGE_CDN_HOSTS | {'edge.forgecdn.net'}))

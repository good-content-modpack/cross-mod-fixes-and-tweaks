"""Keep pinned Forge CDN downloads on the reviewed HTTPS origins at every hop."""
from urllib.parse import urlsplit
from urllib.request import HTTPRedirectHandler, build_opener

FORGE_CDN_HOSTS = frozenset(('mediafilez.forgecdn.net', 'media.forgecdn.net'))


def valid_origin(url, hosts=FORGE_CDN_HOSTS):
    if any(ord(c) <= 32 or ord(c) == 127 for c in url) or '\\' in url:
        return False
    try:
        parts = urlsplit(url)
        return (parts.scheme == 'https' and parts.hostname in hosts and parts.port in (None, 443)
                and parts.username is None and parts.password is None and not parts.fragment)
    except ValueError:
        return False


class PinnedRedirect(HTTPRedirectHandler):
    def __init__(self, hosts):
        self.hosts = hosts

    def redirect_request(self, request, fp, code, message, headers, newurl):
        if not valid_origin(newurl, self.hosts):
            raise OSError('Unreviewed Forge CDN redirect origin')
        return super().redirect_request(request, fp, code, message, headers, newurl)


def open_pinned_https(request, *, timeout, hosts=FORGE_CDN_HOSTS):
    if not valid_origin(request.full_url, hosts):
        raise OSError('Unreviewed Forge CDN download origin')
    return build_opener(PinnedRedirect(hosts)).open(request, timeout=timeout)

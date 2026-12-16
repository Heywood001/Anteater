# Anteater website

Static site (HTML, CSS, JS). No server code, no build step.

- `index.html` home page: app download (always the newest GitHub release), web tools, install steps.
- `terms.html`, `privacy.html` rules pages. Takedown email still to add (see TODO in terms.html).
- `assets/` styles, script (matrix rain, taglines, latest version), logo and icons.
- `.htaccess` forces HTTPS and sets caching on Apache/cPanel hosting.

## Put it online (cPanel)
Upload everything in this folder, including `.htaccess`, to the subdomain's document root
(for example `/home/<user>/anteater.<domain>`). Turn on AutoSSL for the subdomain.

Coming this week: `torrent/` (magnet and torrent client) and `links/` (multi-part link downloader).

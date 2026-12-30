# Qaamuus Web App (Free Preview & Hosting)

This standalone Progressive Web App (PWA) mirrors the Qaamuus Android app—using all 47,540 Somali dictionary entries, official Somali alphabetical order, forgiving search, tap-every-word navigation, **EreyLe Halxidhaale**, and **Qeexidda**—with zero build step and zero paid domain required.

## Test Locally
```bash
python3 -m http.server 8080 -d webapp
```
Then open `http://localhost:8080` in your browser.

## Free Hosting Options (No Domain Needed)
- **Netlify Drop:** Drag and drop the `webapp/` folder onto `https://app.netlify.com/drop` for an instant shareable HTTPS link.
- **GitHub Pages:** Push this repo to GitHub and serve the `webapp/` folder via Pages or GitHub Actions for a free `*.github.io` URL.
- **Cloudflare Pages / Vercel:** Point directly to the `webapp/` folder with no build command.

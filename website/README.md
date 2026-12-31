# Stikr Sticker Factory

A standalone Android download site. The entry point is [index.html](index.html). The site uses local artwork, the self-hosted Anton Latin 400 face from @fontsource/anton 5.2.6 (see assets/anton-OFL.txt), system fonts, plain CSS and browser JavaScript. There is no package install or build step.

## Run and verify

From the repository root:

```sh
python -m http.server 8765 --bind 127.0.0.1 --directory website
node --check website/factory.js
```

Open http://127.0.0.1:8765/. Check the artwork and Download for Android button at desktop and mobile widths. Scroll within the pinned hero. Check the rollers and paper feed, the peel around 49% to 56.5%, and the handoff to the phone at 93%. Scroll back to the beginning. The starting artwork should return and the press and phone should keep their positions. Check The press, Download and Back to top links. With reduced motion enabled before loading, check that the original hero is static and the browser skips the motion assets.

## Artwork and motion

The original transparent hero layers stay in place. The local assets/motion/manifest.json maps 37 timeline samples to 23 transparent press patches. The player decodes the complete set before enabling the pinned scroll area. It transforms the sticker destination from the phone's local coordinates into the hero's coordinate system, then replaces the flying sticker with the finished screen on landing. If an image fails to decode, the static page and direct APK links remain available.

The editable Blender composite, source artwork, generation scripts and verification files are in [docs/source/exact-art-source.zip](../docs/source/exact-art-source.zip), outside the served website. The production site needs only the HTML, CSS, JS and assets listed below.

## Static hosting and APK updates

Serve the contents of this directory as the root of a static HTTPS site. The relative asset paths also work under a subdirectory. Copy index.html, style.css, factory.js and assets/ into any distributable archive. The existing docs site's Pages workflow serves a different directory.

The two download anchors link directly to the public GitHub release asset at https://github.com/mrduhlol/stikr/releases/download/v0.7/stikr.apk. For later releases, verify the tagged asset anonymously, then update both anchors, the release notes link and the version and size shown beside the download. If a release is private, replace both download links with a visible preview availability message until a public official asset exists.

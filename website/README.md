# Stikr Sticker Factory

A standalone Android download site. The entry point is [index.html](index.html). The site uses local artwork, the self-hosted Anton Latin 400 face from @fontsource/anton 5.2.6 (see assets/anton-OFL.txt), system fonts, plain CSS and browser JavaScript. There is no package install or build step.

## Run and verify

From the repository root:

```sh
python -m http.server 8765 --bind 127.0.0.1 --directory website
node --check website/factory.js
```

Open http://127.0.0.1:8765/. Check the artwork and Download for Android button at desktop and mobile widths. Follow The press and scroll both ways through the six-second animation. At the middle frame, check for the extended paper. At the end, check for the sticker inside the green WhatsApp bubble. Test reduced motion with a reload and check that only the poster is loaded. Check the console and network panel for errors or unexpected requests.

The supplied Blender GLB contains an animated camera and 15 clips. The page seeks all clips together using the absolute scroll position. The WebGL renderer is loaded on demand. If WebGL 2 is unavailable, a silent 73-frame Blender MP4 seeks from 0 to 6 seconds. Disable WebGL and reload to check the video in both directions. Reduced motion uses the static poster and skips both animation assets. The hero phone shows the upcoming Dial design.

## Rebuilding the optional renderer bundle

The repository includes the production bundle and Three.js MIT license. To regenerate assets/scene.js after changing src/scene.mjs, run these commands from website/ in a disposable checkout.

```sh
npm install --no-save --package-lock=false three@0.180.0 esbuild@0.25.10
npx --no-install esbuild src/scene.mjs --bundle --format=esm --minify --outfile=assets/scene.js
```

## Static hosting and APK updates

Serve the contents of this directory as the root of a static HTTPS site. The relative asset paths also work under a subdirectory. Copy index.html, style.css, factory.js and assets/ into any distributable archive. The existing docs site's Pages workflow serves a different directory.

The two download anchors link directly to the public GitHub release asset at https://github.com/mrduhlol/stikr/releases/download/v0.7/stikr.apk. For later releases, verify the tagged asset anonymously, then update both anchors, the release notes link and the version and size shown beside the download. If a release is private, replace both download links with a visible preview availability message until a public official asset exists.

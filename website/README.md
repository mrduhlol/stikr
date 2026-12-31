# Stikr Sticker Factory

A standalone Android download site. The entry point is [index.html](index.html). The site uses local artwork, the self-hosted Anton Latin 400 face from @fontsource/anton 5.2.6 (see assets/anton-OFL.txt), system fonts, plain CSS and browser JavaScript. There is no package install or build step.

## Run and verify

From the repository root:

```sh
python -m http.server 8765 --bind 127.0.0.1 --directory website
node --check website/factory.js
```

Open http://127.0.0.1:8765/. Check the artwork and Download for Android button at desktop and mobile widths. Follow Features and scroll through the press, Dial and chat in both directions. Drag the Dial or tab to its slider and use the arrow keys. Enable reduced motion in your OS or browser and refresh to see the static composition. Check the console and network panel for errors or unexpected requests. The page makes no third-party requests until a GitHub link is followed.

The production artwork is resized from the supplied transparent WebP layers and peeled-S icon. The motion uses CSS perspective and scroll-positioned raster layers. The Dial in the story is an interactive web illustration of an unreleased redesign.

## Static hosting and APK updates

Serve the contents of this directory as the root of a static HTTPS site. The relative asset paths also work under a subdirectory. Copy index.html, style.css, factory.js and assets/ into any distributable archive. The existing docs site's Pages workflow serves a different directory.

The two download anchors link directly to the public GitHub release asset at https://github.com/mrduhlol/stikr/releases/download/v0.7/stikr.apk. For later releases, verify the tagged asset anonymously, then update both anchors, the release notes link and the version and size shown beside the download. If a release is private, replace both download links with a visible preview availability message until a public official asset exists.

## [4.0.2](https://github.com/gravitee-io/gravitee-policy-cache/compare/4.0.1...4.0.2) (2026-12-09)


### Bug Fixes

* **cache-policy:** follow shared cache rules from RFC 9111 ([6d2c691](https://github.com/gravitee-io/gravitee-policy-cache/commit/6d2c691310c328b5fee9119331fbcab12746fde9))

## [4.0.1](https://github.com/gravitee-io/gravitee-policy-cache/compare/4.0.0...4.0.1) (2026-10-06)


### Bug Fixes

* **deps:** bump gravitee-apim to 4.12.21 ([00b695a](https://github.com/gravitee-io/gravitee-policy-cache/commit/00b695a91d1d6c6c35070bc8915b056a6c753ea0))

# [4.0.0](https://github.com/gravitee-io/gravitee-policy-cache/compare/3.0.1...4.0.0) (2026-06-24)


### Bug Fixes

* adapt allowRefreshAction integration test to binary-frame cache API ([c3ba2e7](https://github.com/gravitee-io/gravitee-policy-cache/commit/c3ba2e7085da3dfbd14c0c30d10a0bd11dff7810))
* bump apim dependency to 4.12.0-milestone.1 ([c2a5885](https://github.com/gravitee-io/gravitee-policy-cache/commit/c2a588563aa0d0fa301f7aa9757e17c858a140ef))


### Features

* **cache-policy:** store responses as a binary frame (APIM-13628) ([3bbf7d7](https://github.com/gravitee-io/gravitee-policy-cache/commit/3bbf7d7263e43c1ca93dbd7f414ad53ecdb580f2))
* **cache-policy:** use async Cache API (APIM-13557) ([d2f658d](https://github.com/gravitee-io/gravitee-policy-cache/commit/d2f658d4f3150ac43a1c750bf38b15d4b5822d63))
* upgrade to Vertx5 ([126039f](https://github.com/gravitee-io/gravitee-policy-cache/commit/126039ff5bf62b393dfa19ce10c3c794daa7e6d7))


### BREAKING CHANGES

* upgrade to vertx5

## [3.0.1](https://github.com/gravitee-io/gravitee-policy-cache/compare/3.0.0...3.0.1) (2026-05-20)


### Bug Fixes

* add allowRefreshAction toggle to restrict client-triggered cache resets ([a20e8fe](https://github.com/gravitee-io/gravitee-policy-cache/commit/a20e8fe9881bc7c6e34c408ec28af769ed17c235))

# [3.0.0](https://github.com/gravitee-io/gravitee-policy-cache/compare/2.0.7...3.0.0) (2025-12-11)


### Features

* enable for MCP Proxy API ([6518f95](https://github.com/gravitee-io/gravitee-policy-cache/commit/6518f956bfb5e96d55709c1a64192ec09d4d3d88))
* update to the latest version 4.10 of apim ([b4aa27c](https://github.com/gravitee-io/gravitee-policy-cache/commit/b4aa27c9411e9f1a0eb344b36320a819fcc472c0))


### BREAKING CHANGES

* The policy has been updated to use the latest APIM version and is now compatible
only with APIM 4.10 and above

# [3.0.0-alpha.1](https://github.com/gravitee-io/gravitee-policy-cache/compare/2.1.0-alpha.1...3.0.0-alpha.1) (2025-11-26)


### Features

* update to the latest version 4.10 of apim ([b4aa27c](https://github.com/gravitee-io/gravitee-policy-cache/commit/b4aa27c9411e9f1a0eb344b36320a819fcc472c0))


### BREAKING CHANGES

* The policy has been updated to use the latest APIM version and is now compatible
only with APIM 4.10 and above

# [2.1.0-alpha.1](https://github.com/gravitee-io/gravitee-policy-cache/compare/2.0.7...2.1.0-alpha.1) (2025-11-07)


### Features

* enable for MCP Proxy API ([6518f95](https://github.com/gravitee-io/gravitee-policy-cache/commit/6518f956bfb5e96d55709c1a64192ec09d4d3d88))

## [2.0.7](https://github.com/gravitee-io/gravitee-policy-cache/compare/2.0.6...2.0.7) (2024-12-03)


### Bug Fixes

* increase maxStringLength for ObjectMapper to max int to allow caching large payload ([e0afc1e](https://github.com/gravitee-io/gravitee-policy-cache/commit/e0afc1e76bb757b1e19c0d0b39852eaa278b8136))

## [2.0.6](https://github.com/gravitee-io/gravitee-policy-cache/compare/2.0.5...2.0.6) (2024-04-23)


### Bug Fixes

* **cache:** cache invoker and cache policy v4 tests added ([f8dd257](https://github.com/gravitee-io/gravitee-policy-cache/commit/f8dd257df20c33f7dcf110cb4136e046cb67291d))
* **cache:** resolve ttl based on the cache policy config ([8739ac1](https://github.com/gravitee-io/gravitee-policy-cache/commit/8739ac11919dd80699f3641d3eeb19044111fdb3))

## [2.0.5](https://github.com/gravitee-io/gravitee-policy-cache/compare/2.0.4...2.0.5) (2024-04-17)


### Bug Fixes

* **cache:** evaluate response condition before store in cache ([8026394](https://github.com/gravitee-io/gravitee-policy-cache/commit/8026394660e7afab4fefcfdb41e50bb07034f160))

## [2.0.4](https://github.com/gravitee-io/gravitee-policy-cache/compare/2.0.3...2.0.4) (2024-04-16)


### Bug Fixes

* **cache:** encode and decode content while storing in cache to allow storing octet-stream data ([1f22a02](https://github.com/gravitee-io/gravitee-policy-cache/commit/1f22a020b5e63310eef633a81225b4cd2cec98a1))

## [2.0.3](https://github.com/gravitee-io/gravitee-policy-cache/compare/2.0.2...2.0.3) (2024-04-05)


### Bug Fixes

* **cache:** deep copy of the mutable headers to avoid problems while async store in cache ([fde9bf6](https://github.com/gravitee-io/gravitee-policy-cache/commit/fde9bf64505fa5da8946d10504f18f3e3a50917a))

## [2.0.2](https://github.com/gravitee-io/gravitee-policy-cache/compare/2.0.1...2.0.2) (2023-09-29)


### Bug Fixes

* correct typo in cache bypass instructions ([f6c98b3](https://github.com/gravitee-io/gravitee-policy-cache/commit/f6c98b3d162d15f999b981c6ad5f10a0b6208f8d))

## [2.0.1](https://github.com/gravitee-io/gravitee-policy-cache/compare/2.0.0...2.0.1) (2023-07-20)


### Bug Fixes

* update policy description ([a19677f](https://github.com/gravitee-io/gravitee-policy-cache/commit/a19677f5364dc7d15d4d938316b32ea7db0b1170))

# [2.0.0](https://github.com/gravitee-io/gravitee-policy-cache/compare/1.16.0...2.0.0) (2023-07-18)


### chore

* **deps:** update gravitee-parent ([a8ae21b](https://github.com/gravitee-io/gravitee-policy-cache/commit/a8ae21b8c538ec1ca81392fb498048ba64184f2b))


### Features

* clean and validate json schema for v4 ([bec42c3](https://github.com/gravitee-io/gravitee-policy-cache/commit/bec42c365b98b81dc93dd912c6aa2e191e465047))
* improve special resource type ui component to make it generic ([a140685](https://github.com/gravitee-io/gravitee-policy-cache/commit/a14068540d1903f739fcc8715830cbd63f822563))
* Make cache policy compatible wit V4 API ([38023b2](https://github.com/gravitee-io/gravitee-policy-cache/commit/38023b237dbf67553f0ad2cb3be0e0a5c24a7770))


### BREAKING CHANGES

* **deps:** require Java17
* This implementation is using the dependencies introduced by Gravitee V4.0

# [2.0.0-alpha.3](https://github.com/gravitee-io/gravitee-policy-cache/compare/2.0.0-alpha.2...2.0.0-alpha.3) (2023-06-30)


### Features

* improve special resource type ui component to make it generic ([a140685](https://github.com/gravitee-io/gravitee-policy-cache/commit/a14068540d1903f739fcc8715830cbd63f822563))

# [2.0.0-alpha.2](https://github.com/gravitee-io/gravitee-policy-cache/compare/2.0.0-alpha.1...2.0.0-alpha.2) (2023-06-27)


### Features

* clean and validate json schema for v4 ([bec42c3](https://github.com/gravitee-io/gravitee-policy-cache/commit/bec42c365b98b81dc93dd912c6aa2e191e465047))

# [2.0.0-alpha.1](https://github.com/gravitee-io/gravitee-policy-cache/compare/1.16.0...2.0.0-alpha.1) (2023-06-20)


### Features

* Make cache policy compatible wit V4 API ([38023b2](https://github.com/gravitee-io/gravitee-policy-cache/commit/38023b237dbf67553f0ad2cb3be0e0a5c24a7770))


### BREAKING CHANGES

* This implementation is using the dependencies introduced by Gravitee V4.0

# [1.16.0](https://github.com/gravitee-io/gravitee-policy-cache/compare/1.15.2...1.16.0) (2023-05-05)


### Features

* introduce a binary serialization mode to deal with encoding issue ([1282e8e](https://github.com/gravitee-io/gravitee-policy-cache/commit/1282e8e0abfa88c4eae0be9017986c07de1c306b))

## [1.15.2](https://github.com/gravitee-io/gravitee-policy-cache/compare/1.15.1...1.15.2) (2022-10-12)


### Bug Fixes

* use query parameters when hashing cache key ([d959fc4](https://github.com/gravitee-io/gravitee-policy-cache/commit/d959fc446d30c79ce55fc1658bbe56d203c6e904))

## [1.15.1](https://github.com/gravitee-io/gravitee-policy-cache/compare/1.15.0...1.15.1) (2022-04-28)


### Bug Fixes

* choose the method to cache and add a response condition ([775ad69](https://github.com/gravitee-io/gravitee-policy-cache/commit/775ad6908ab55404d63469027c6bd4a4fd50573e)), closes [gravitee-io/issues#6980](https://github.com/gravitee-io/issues/issues/6980)

# [1.15.0](https://github.com/gravitee-io/gravitee-policy-cache/compare/1.14.0...1.15.0) (2022-02-08)


### Features

* choose the method to cache and add a response condition ([175a21e](https://github.com/gravitee-io/gravitee-policy-cache/commit/175a21ebba83c9cb4c42e4d44dc3a4b2f6f97aa8)), closes [gravitee-io/issues#6980](https://github.com/gravitee-io/issues/issues/6980)

## [1.13.1](https://github.com/gravitee-io/gravitee-policy-cache/compare/1.13.0...1.13.1) (2022-02-08)


### Bug Fixes

* choose the method to cache and add a response condition ([775ad69](https://github.com/gravitee-io/gravitee-policy-cache/commit/775ad6908ab55404d63469027c6bd4a4fd50573e)), closes [gravitee-io/issues#6980](https://github.com/gravitee-io/issues/issues/6980)

# [1.14.0](https://github.com/gravitee-io/gravitee-policy-cache/compare/1.13.0...1.14.0) (2022-01-21)


### Features

* **headers:** Internal rework and introduce HTTP Headers API ([c485c5f](https://github.com/gravitee-io/gravitee-policy-cache/commit/c485c5ff9a5d6f550ed816f1387bfb3dc0c80cf3)), closes [gravitee-io/issues#6772](https://github.com/gravitee-io/issues/issues/6772)

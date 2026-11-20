.PHONY: build build-release build-fdroid build-payments install install-release install-fdroid install-payments test test-unit test-android detekt dep-guard clean

# Build
build:
	./gradlew :app:assembleDevBlackDebug

build-release:
	./gradlew :app:assemblePlayProdRelease

build-fdroid:
	./gradlew :app:assembleFdroidProdRelease

# Payments build - uses devProd variant (package: proton.android.pass.dev)
# Usage: make build-payments PROD_ENV_URL=<environment host>
build-payments:
	@test -n "$(PROD_ENV_URL)" || { echo "PROD_ENV_URL is empty: run 'make build-payments PROD_ENV_URL=<environment host>'" >&2; exit 1; }
	./gradlew :app:assembleDevProdDebug

# Install
install:
	./gradlew :app:installDevBlackDebug

install-release:
	./gradlew :app:installPlayProdRelease

install-fdroid:
	./gradlew :app:installFdroidProdRelease

install-payments:
	@test -n "$(PROD_ENV_URL)" || { echo "PROD_ENV_URL is empty: run 'make install-payments PROD_ENV_URL=<environment host>'" >&2; exit 1; }
	./gradlew :app:installDevProdDebug

# Lint
detekt:
	./gradlew multiModuleDetekt

# Dependency guard
dep-guard:
	./gradlew :app:dependencyGuardBaseline

# Test
test: test-unit

test-unit:
	./gradlew testDevDebugUnitTest -x :pass:screenshot-tests:testDevDebugUnitTest --no-configuration-cache

test-android:
	./gradlew pixel2api30DebugAndroidTest :app:pixel2api30DevBlackDebugAndroidTest --continue

# Clean
clean:
	./gradlew clean

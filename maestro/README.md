# Maestro tests

This directory contains a series of automated tests that are run using `maestro`.

For installing the tool please refer to the [official documentation](https://maestro.mobile.dev/getting-started/installing-maestro).

## Set up a device

We have a script that ensures the device has all the prerequirements for running all the tests:

```
$ ./setE2eAutofill.sh
```

It will:

* Make sure the expected browser APKs are downloaded in the local host and ready to be installed.
* Check that the E2E Autofill app is installed.
* Check that the Autofill sample app is installed.
* Set the E2E autofill service.
* Uninstall the expected browsers (if they exist) to make sure no data from previous executions is left over.
* Install the expected browsers.
* Run the setup process for the browsers

## Launch android app tests

For running the autofill tests that use the Autofill sample app, you may run the following command:

```
$ maestro test autofill-app-test.yaml
```

## Launch firefox tests

For running the firefox tests, you may run the following command:

```
$ maestro test firefox-autofill.yaml
```

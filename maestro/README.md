# Maestro tests

This directory contains a series of automated tests that are run using `maestro`.

For installing the tool please refer to the [official documentation](https://maestro.mobile.dev/getting-started/installing-maestro).

## Set up a device

We have a script that ensures the device has all the prerequirements for running all the tests:

```
$ ./setupDevice.sh <arm|x86>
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

## Launch browser tests

In order to launch the browser tests, you will need to start the docker image that serves the test pages. In order to do so, run:

```shell
$ docker pull gitlab.protontech.ch:4567/web-team/pass/protonpass-fathom:latest
$ docker run -it --rm -p 7890:80 gitlab.protontech.ch:4567/web-team/pass/protonpass-fathom:latest
```

If you don't have access to the registry you need to create a personal access token with read_registry permissions and use it to log in to the registry with:
```shell
$ docker login gitlab.protontech.ch:4567
```

Then, fetch your local IP (by running something like `ip a | grep 192`) and use it as the `BASE_URL` for the following commands.

Make sure to add `http://` at the start, so if your IP is 192.168.1.23, you should use `http://192.168.1.23:7890` as the `BASE_URL`.

## Launch firefox tests

For running the firefox tests, you can run the following command:

```
$ ./runFirefoxTests.sh BASE_URL
```

## Launch chrome tests

For running the chrome tests, you can run the following command:

```
$ ./runChromeTests.sh BASE_URL
```

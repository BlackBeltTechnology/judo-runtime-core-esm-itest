#!/bin/bash

# exit immediately if commands fail
set -e

cd $( dirname "$0" )
readonly CURR_DIR=$( pwd -P )

cd ../judo-runtime-core

mvn clean install -Dmaven.test.skip -P!verify-feature

cd $CURR_DIR

mvn clean install

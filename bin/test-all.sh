#! /bin/bash
# Runs the core tests across mongo server x driver x mapper combinations; prompts for any not given.
# Usage: bin/test-all.sh [-s server|all] [-d driver|all] [-m mapper|all] [-t test] [-n (skip build)]
set -o pipefail

SKIP_BUILD=false

while getopts "s:d:m:t:n" opt; do
  case $opt in
    s) SERVERS="$OPTARG" ;;
    d) DRIVERS="$OPTARG" ;;
    m) MAPPERS="$OPTARG" ;;
    t) TEST="$OPTARG" ;;
    n) SKIP_BUILD=true ;;
    *) echo "Usage: $0 [-s server] [-d driver] [-m mapper] [-t test] [-n]" >&2; exit 1 ;;
  esac
done

# one of BuildMatrix's outputs, e.g. mongo_versions=['8.2.1', '8.0.4'], as a space-separated list
function matrix() {
  echo "$MATRIX" | sed -n "s|^$1=||p" | tr -d "[],'"
}

function findRoot() {
  CUR=$( pwd )
  while [ ! -d .mvn ]
  do
    cd ..
  done
  ROOT=$( pwd )
  cd "$CUR"
}

function selectServers() {
  LIST=$( matrix mongo_versions )
  if [ -z "$SERVERS" ]
  then
    PS3="Select a server version: "
    select SERVER in all $LIST
    do
      case $SERVER in
        all)
          SERVERS=$LIST
          ;;
        *)
          SERVERS=$SERVER
          ;;
      esac
      break
    done
  elif [ "$SERVERS" = "all" ]
  then
    SERVERS=$LIST
  fi
}

function selectDrivers() {
  LIST=$( matrix driver_versions )
  if [ -z "$DRIVERS" ]
  then
    PS3="Select a driver version: "
    select DRIVER in all $LIST
    do
      case $DRIVER in
        all)
          DRIVERS=$LIST
          ;;
        *)
          DRIVERS=$DRIVER
          ;;
      esac
      break
    done
  elif [ "$DRIVERS" = "all" ]
  then
    DRIVERS=$LIST
  fi
}

function selectMappers() {
  if [ -z "$MAPPERS" ]
  then
    PS3="Select a mapper: "
    select MAPPER in all reflection critter
    do
      case $MAPPER in
        all)
          MAPPERS="reflection critter"
          ;;
        *)
          MAPPERS=$MAPPER
          ;;
      esac
      break
    done
  elif [ "$MAPPERS" = "all" ]
  then
    MAPPERS="reflection critter"
  fi
}

findRoot
cd "$ROOT"
if [ "$SERVERS" != "all" ] && [ "$SERVERS" ] && [ "$DRIVERS" != "all" ] && [ "$DRIVERS" ]
then
  MATRIX=""
else
  MATRIX=$( .github/BuildMatrix.java ) || { echo "BuildMatrix.java failed" >&2; exit 1; }
fi
selectServers
selectDrivers
selectMappers
[ "$SERVERS" ] && [ "$DRIVERS" ] && [ "$MAPPERS" ] || { echo "no server, driver or mapper versions to test" >&2; exit 1; }

TEST_ARGS=()
[ "$TEST" ] && TEST_ARGS=( "-Dtest=$TEST" )

$SKIP_BUILD || mvn install -DskipTests
mkdir -p target

rm -f target/mongo-*

FAILURES=""
for SERVER in $SERVERS
do
   for DRIVER in $DRIVERS
   do
      for MAPPER in $MAPPERS
      do
         echo "***"
         echo "*** testing with mongo $SERVER and driver $DRIVER and mapper $MAPPER $TEST"
         echo "***"
         OUTFILE="target/mongo-$SERVER-driver-$DRIVER-mapper-$MAPPER.txt"
         mvn -e surefire:test \
            -Dmongodb=$SERVER \
            -Ddriver.version=$DRIVER \
            -Dmorphia.mapper=$MAPPER \
            -Dsurefire.failIfNoSpecifiedTests=false \
            "${TEST_ARGS[@]}" | tee "$OUTFILE"
         if [ $? -ne 0 ]
         then
           FAILURES="${FAILURES}\t--- mongo $SERVER and driver $DRIVER and mapper $MAPPER\n"
         fi
      done
   done
done

if [ ! -z "$FAILURES" ]
then
  echo -e "*** Failures:\n$FAILURES"
  exit 1
fi
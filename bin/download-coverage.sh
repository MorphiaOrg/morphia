#! /bin/bash

mkdir -p target/
gh run download -D target/ $(gh run list --workflow=build.yml --limit 1 --json databaseId -q '.[0].databaseId')


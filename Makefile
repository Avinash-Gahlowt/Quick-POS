SHELL := /bin/bash

.PHONY: install test build up down quality

install:
	cd apps/api && mvn -B -q dependency:go-offline
	test -f pnpm-lock.yaml || npm install -g pnpm@9.15.4

test:
	cd apps/api && mvn -B test
	pnpm -r test

build:
	cd apps/api && mvn -B -DskipTests package
	pnpm -r build

up:
	docker compose -f infra/docker-compose.yml up --build

down:
	docker compose -f infra/docker-compose.yml down -v

quality:
	make test
	make build

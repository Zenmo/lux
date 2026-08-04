@echo off
rem Dubbelklik: start de design-review-presentatie en opent de browser.
cd /d "%~dp0"
start "" http://localhost:5183/
node serve.mjs

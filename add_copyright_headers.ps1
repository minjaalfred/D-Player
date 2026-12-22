# Adds the GPL-3.0 copyright header to every Kotlin source file that doesn't have one.
# Run from the D:\DPlayer folder:
#   powershell -ExecutionPolicy Bypass -File .\add_copyright_headers.ps1
# Commit your work first, so you can review the changes with git diff.

$root = Join-Path $PSScriptRoot "app\src"

$header = @"
/*
 * Copyright (C) 2026 minjaalfred
 *
 * This file is part of D-Player.
 *
 * D-Player is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * D-Player is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with D-Player.  If not, see <https://www.gnu.org/licenses/>.
 */

"@

# UTF-8 without a byte-order mark, which Kotlin compilers handle best
$utf8 = New-Object System.Text.UTF8Encoding($false)

$added = 0
$skipped = 0

Get-ChildItem -Path $root -Recurse -Filter *.kt | ForEach-Object {
    $text = [System.IO.File]::ReadAllText($_.FullName)
    if ($text -match "Copyright \(C\)") {
        $skipped++
    } else {
        [System.IO.File]::WriteAllText($_.FullName, $header + $text, $utf8)
        $added++
        Write-Host "Added header: $($_.FullName)"
    }
}

Write-Host ""
Write-Host "Done. Added to $added file(s), skipped $skipped file(s) that already had a notice."

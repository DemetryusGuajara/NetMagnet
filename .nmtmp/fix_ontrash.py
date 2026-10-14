p = r'app\src\main\java\com\example\MainActivity.kt'
lines = open(p, encoding='utf-8').read().splitlines()

new_block = [
    '                    onTrash = {',
    '                        scope.launch {',
    '                            val path = app.apkPath',
    '                            // Always delete the internal APK file if it exists',
    '                            if (path != null) {',
    '                                withContext(Dispatchers.IO) {',
    '                                    try {',
    '                                        File(path).delete()',
    '                                    } catch (_: Exception) {',
    '                                    }',
    '                                }',
    '                            }',
    '                            // ALWAYS remove from list (and all associated data), regardless of file existence',
    '                            dao.deleteWebApp(app)',
    '                            dao.deleteAccountsForWebApp(app.id)',
    '                            dao.deleteBookmarksForWebApp(app.id)',
    '                            dao.deleteScriptsForWebApp(app.id)',
    '                            dao.deleteCssForWebApp(app.id)',
    '                            Toast.makeText(',
    '                                context,',
    '                                "App removido da lista. O app instalado no sistema foi mantido.",',
    '                                Toast.LENGTH_LONG',
    '                            ).show()',
    '                        }',
    '                    },'
]

# Replace lines 627-655 (0-indexed: 627-655)
# Original block is lines 627-655 inclusive (29 lines)
# New block is 24 lines
lines[627:656] = new_block

open(r'app\src\main\java\com\example\MainActivity.kt', 'w', encoding='utf-8').write('\n'.join(lines) + '\n')
print('Done')
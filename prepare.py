"""Restore the untracked city and media assets of testmod 0.5.1."""
from pathlib import Path, PurePosixPath
from tempfile import TemporaryDirectory, NamedTemporaryFile
from urllib.request import urlopen
from zipfile import ZipFile
from hashlib import sha256
from shutil import copyfileobj
import argparse

ROOT = Path(__file__).resolve().parent
NAME = 'testmod-0.5.1-source.zip'
URL = 'https://github.com/AndreyMinyay1o/testmod/releases/download/v0.5.1/' + NAME
EXPECTED = '449f47293c220205271c7d5ef490104edbd2bcc5b7009d5cec813e84161fc157'


def sha(path):
    digest = sha256()
    with path.open('rb') as src:
        for chunk in iter(lambda: src.read(1024 * 1024), b''):
            digest.update(chunk)
    return digest.hexdigest()


def restore(archive, paths):
    if sha(archive) != EXPECTED:
        raise SystemExit('SHA-256 не совпадает. Распаковка отменена.')
    with ZipFile(archive) as source:
        for dest, key in paths:
            member = source.getinfo('testmod/' + key)
            dest.parent.mkdir(parents=True, exist_ok=True)
            with source.open(member) as src, NamedTemporaryFile(dir=dest.parent, delete=False) as tmp:
                temp = Path(tmp.name)
                try:
                    copyfileobj(src, tmp)
                    tmp.close()
                    if not dest.exists() and not dest.is_symlink():
                        temp.replace(dest)
                finally:
                    tmp.close()
                    temp.unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('archive', nargs='?', type=Path, help='Локальный архив ' + NAME)
    args = parser.parse_args()
    missing = []
    for key in (ROOT / 'assets.list').read_text(encoding='utf-8').splitlines():
        p = PurePosixPath(key)
        if p.is_absolute() or '..' in p.parts or '\\' in key or ':' in key:
            raise SystemExit('Некорректный путь в assets.list')
        if not key.startswith(('docs/', 'libs/', 'src/main/resources/', 'src/ultra/resources/')):
            raise SystemExit('Неизвестный каталог ресурсов')
        dest = ROOT / key
        if ROOT not in dest.resolve().parents:
            raise SystemExit('Выход за пределы проекта')
        if not dest.exists() and not dest.is_symlink():
            missing.append((dest, key))
    if not missing:
        print('Все ресурсы уже на месте.')
        return
    if args.archive:
        restore(args.archive, missing)
    else:
        with TemporaryDirectory() as work:
            target = Path(work) / NAME
            print('Загружаем файлы для сборки из GitHub Releases…')
            with urlopen(URL, timeout=120) as src, target.open('wb') as dst:
                copyfileobj(src, dst)
            restore(target, missing)
    print(f'Восстановлено файлов: {len(missing)}. Теперь можно запустить gradle clean build.')


if __name__ == '__main__':
    main()

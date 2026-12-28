"""Exercise qLib with real R3 server packets and stock ViaRewind on loopback."""
import argparse
import io
import json
import os
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import time
import zipfile

HERE = Path(__file__).resolve().parent
cli = argparse.ArgumentParser()
cli.add_argument('--core', type=Path, required=True)
cli.add_argument('--eula-agreed', action='store_true', required=True)
cli.add_argument('--with-grim', action='store_true')
args = cli.parse_args()
sys.path.insert(0, str(args.core.resolve()/'tools/r3'))
from smoke import JAR, ROOT, backend, string, number, text, validate_jar
from packet_stack import PROVIDER, TARGET, LITE, verify
from velocity_test import Victim


class Viewer(Victim):
    def __init__(self, port, protocol):
        self.data = []
        super().__init__(port, protocol)

    def receive(self):
        k, pkt = super().receive()
        self.data.append((k, pkt.getvalue()[pkt.tell():]))
        return k, pkt

    def packets(self, key):
        return [p for k, p in self.data if k == key]

    def contains(self, msg):
        return any(msg in p for _, p in self.data)

    def interact(self):
        pos, = self.packets(0x36)
        if self.protocol != 47:
            x, y, z = struct.unpack('>iii', pos)
            pos = struct.pack('>ihi', x, y, z)
        lines = ['Reply', '', '', '']
        if self.protocol == 47:
            lines = [json.dumps(s) for s in lines]
        self.send(0x12, pos + b''.join(map(string, lines)))
        self.send(0x16, b'\x02')
        self.send(0x16, b'\x02')
        self.send(0x0d, b'\x00')
        self.send(0x0d, b'\x00')

    def verify_create(self):
        for marker in (b'QLIB_TAB', b'QLIB_HOLO', b'QLIB_BAR'):
            assert self.contains(marker), (self.protocol, marker)
        assert self.contains(b'QLIB_HEADER') == (self.protocol == 47), self.protocol
        team, = [io.BytesIO(p) for p in self.packets(0x3e) if b'qSuffix' in p]
        assert text(team) == 'LongTeamNam~e721'
        assert team.read(1) == b'\0'
        text(team)
        assert text(team) == '0123456789012345' and text(team) == 'qSuffix'
        score, = [io.BytesIO(p) for p in self.packets(0x3c) if b'SharedScoreEntry' in p]
        expected = 'SharedScoreEntry123456789' if self.protocol == 47 else 'SharedScoreEntry'
        assert text(score) == expected and score.read(1) == b'\0' and text(score) == 'guard'
        assert (number(score) if self.protocol == 47 else int.from_bytes(score.read(4), 'big')) == 72
        assert not score.read()
        self.fake_ids = []
        for packet in self.packets(0x0f):
            if b'QLIB_HOLO' in packet or b'QLIB_BAR' in packet:
                self.fake_ids.append(number(io.BytesIO(packet)))
        for packet in self.packets(0x1c):
            if b'QLIB_HOLO' in packet or b'QLIB_BAR' in packet:
                i = number(io.BytesIO(packet)) if self.protocol == 47 else int.from_bytes(packet[:4], 'big')
                if i not in self.fake_ids:
                    self.fake_ids.append(i)
        assert len(self.fake_ids) == 2, (self.protocol, self.fake_ids)

    def verify_remove(self):
        destroyed = []
        for packet in self.packets(0x13):
            buf = io.BytesIO(packet)
            for _ in range(number(buf)):
                entity = number(buf) if self.protocol == 47 else int.from_bytes(buf.read(4), 'big')
                destroyed.append(entity)
        assert all(i in destroyed for i in self.fake_ids), (self.protocol, self.fake_ids, destroyed)


def configure(data):
    # Seed the isolated config under the data root selected by the core's test harness.
    folder = data/'qLib'
    folder.mkdir()
    (folder/'config.yml').write_text(
        'testing: true\nRedis:\n  Host: 127.0.0.2\nBackboneRedis:\n  Host: 127.0.0.3\n'
        'UUIDCache:\n  Backend: net.frozenorb.qlib.uuid.impl.BukkitUUIDCache\n', encoding='ascii')


def main():
    args.jar = JAR
    args.audit = args.velocity = args.no_compression = False
    validate_jar(JAR)
    verify()
    qlib = HERE.parent/'target/qLib.jar'
    with zipfile.ZipFile(qlib) as jar:
        for name in jar.namelist():
            assert not name.startswith(('org/bukkit/', 'net/minecraft/', 'com/github/retrooper/', 'com/comphenix/')), name
            if name.endswith('.class'):
                body = jar.read(name)
                assert b'v1_7_R4' not in body and b'com/comphenix/' not in body, name
    args.plugin = [ROOT/'reference-1.8/plugins'/name for name in
                   ('ViaVersion-5.13.2.jar', 'ViaBackwards-5.13.2.jar', 'ViaRewind-4.2.1.jar')]
    args.plugin.extend([TARGET/PROVIDER, qlib])
    if args.with_grim:
        args.plugin.append(TARGET/LITE)
    out = ROOT/'target/r3-smoke'
    out.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        directory = Path(tmp)
        subprocess.run([Path(os.environ['JAVA_HOME'])/'bin/javac', '--release', '17', '-proc:none',
                        '-classpath', os.pathsep.join(map(str, [JAR, TARGET/PROVIDER, qlib])),
                        '-d', directory, HERE/'QLibFixture.java'], check=True)
        fixture = directory/'QLibFixture.jar'
        with zipfile.ZipFile(fixture, 'w') as jar:
            jar.writestr('plugin.yml', 'name: QLibFixture\nmain: QLibFixture\nversion: 1\n'
                         'depend: [qLib]\ncommands:\n  qtest: {}\n')
            for file in directory.glob('*.class'):
                jar.write(file, file.name)
        args.plugin.append(fixture)
        with backend(args, out, configure_plugins=configure) as (folder, port, lines, command, _):
            assert (folder/'config/qLib/config.yml').is_file()
            assert not (folder/'plugins/qLib').exists()
            players = []

            def healthy():
                if any(b'ERROR]' in ln or b'Exception:' in ln for ln in lines):
                    raise RuntimeError('See console.log in the disposable server directory')

            def run(action):
                healthy()
                for viewer in players:
                    viewer.data.clear()
                command('qtest ' + action)
                for viewer in players:
                    def finished():
                        healthy()
                        return viewer.contains(('DONE_' + action).encode())
                    viewer.wait_for(set(), finished)

            try:
                healthy()
                for protocol in (4, 5, 47):
                    if players:
                        time.sleep(4.2)
                    players.append(Viewer(port, protocol))
                time.sleep(.6)
                run('create')
                for p in players:
                    p.verify_create()
                    p.interact()
                # Leave client responses in the TCP buffers until all three have sent them.
                for p in players:
                    p.wait_for(set(), lambda: p.contains(b'INV_CLOSE1') and p.contains(b'SIGN_'))
                    assert p.contains(b'SIGN_Reply_OK'), (p.protocol, [msg for msg in p.packets(2) if b'SIGN_' in msg])
                    assert p.contains(b'INV_OPEN1') and not p.contains(b'INV_OPEN2'), (p.protocol, p.packets(2))
                run('change')
                for p in players:
                    assert p.contains(b'QLIB_NEW') and p.contains(b'BAR_NEW'), p.protocol
                    assert not p.contains(b'INV_CLOSE2')
                run('remove')
                for p in players:
                    p.verify_remove()
                healthy()
                print('PASS 4/5/47 tabs, shared scores, teams, holograms, boss bars, inventory and sign input')
            finally:
                for player in players:
                    player.close()


if __name__ == '__main__':
    main()

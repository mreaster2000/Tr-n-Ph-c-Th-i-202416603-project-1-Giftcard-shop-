/*
 * qr.js - Zero-dependency offline QR Code (ISO/IEC 18004, Versions 1-10, ECC Level L) SVG renderer.
 * Ensures VietQR / MoMo QR codes render crisply with zero external CDN requests.
 * Exposes window.QRCodeSVG(text, options) -> SVG string.
 */
(function (global) {
    'use strict';

    // GF(256) exp/log tables with primitive polynomial 0x11d
    const EXP = new Uint8Array(512);
    const LOG = new Uint8Array(256);
    for (let i = 0, x = 1; i < 255; i++) {
        EXP[i] = x;
        LOG[x] = i;
        x <<= 1;
        if (x & 0x100) x ^= 0x11d;
    }
    for (let i = 255; i < 512; i++) EXP[i] = EXP[i - 255];

    function gfMul(a, b) {
        return (a === 0 || b === 0) ? 0 : EXP[LOG[a] + LOG[b]];
    }

    function rsGenerator(degree) {
        let poly = [1];
        for (let i = 0; i < degree; i++) {
            const next = new Array(poly.length + 1).fill(0);
            const factor = EXP[i];
            for (let j = 0; j < poly.length; j++) {
                next[j] ^= poly[j];
                next[j + 1] ^= gfMul(poly[j], factor);
            }
            poly = next;
        }
        return poly;
    }

    function rsRemainder(data, ecLen) {
        const gen = rsGenerator(ecLen);
        const rem = new Uint8Array(ecLen);
        for (let i = 0; i < data.length; i++) {
            const factor = data[i] ^ rem[0];
            rem.copyWithin(0, 1);
            rem[ecLen - 1] = 0;
            for (let j = 0; j < ecLen; j++) {
                rem[j] ^= gfMul(gen[j + 1], factor);
            }
        }
        return rem;
    }

    // Level L specifications for Versions 1..10:
    // [totalDataBytes, ecBytesPerBlock, [[count, dataBytes], ...], alignmentPositions]
    const VERSIONS = [
        null,
        [19,   7,  [[1, 19]],              []],
        [34,  10,  [[1, 34]],              [6, 18]],
        [55,  15,  [[1, 55]],              [6, 22]],
        [80,  20,  [[1, 80]],              [6, 26]],
        [108, 26,  [[1, 108]],             [6, 30]],
        [136, 18,  [[2, 68]],              [6, 34]],
        [156, 20,  [[2, 78]],              [6, 22, 38]],
        [194, 24,  [[2, 97]],              [6, 24, 42]],
        [232, 30,  [[2, 116]],             [6, 26, 46]],
        [274, 18,  [[2, 68], [2, 69]],     [6, 28, 50]]
    ];

    function utf8Bytes(str) {
        if (typeof TextEncoder !== 'undefined') {
            return Array.from(new TextEncoder().encode(String(str)));
        }
        const out = [];
        for (let i = 0; i < str.length; i++) {
            const c = str.charCodeAt(i);
            if (c < 0x80) out.push(c);
            else if (c < 0x800) out.push(0xc0 | (c >> 6), 0x80 | (c & 0x3f));
            else out.push(0xe0 | (c >> 12), 0x80 | ((c >> 6) & 0x3f), 0x80 | (c & 0x3f));
        }
        return out;
    }

    function encodeData(bytes) {
        let ver = 1;
        for (; ver < VERSIONS.length; ver++) {
            const countBits = ver <= 9 ? 8 : 16;
            const maxBits = VERSIONS[ver][0] * 8;
            if (4 + countBits + bytes.length * 8 <= maxBits) break;
        }
        if (ver >= VERSIONS.length) {
            throw new Error('Payload too long for QR v1-10');
        }

        const [totalDataBytes, ecLen, blockGroups] = VERSIONS[ver];
        const bits = [];
        const pushBits = (val, len) => {
            for (let i = len - 1; i >= 0; i--) bits.push((val >>> i) & 1);
        };

        // Byte mode indicator (0100) + byte length + payload bytes
        pushBits(0b0100, 4);
        pushBits(bytes.length, ver <= 9 ? 8 : 16);
        for (const b of bytes) pushBits(b, 8);

        // Terminator & byte alignment
        const capacityBits = totalDataBytes * 8;
        pushBits(0, Math.min(4, capacityBits - bits.length));
        while (bits.length % 8 !== 0) bits.push(0);

        const dataBytes = [];
        for (let i = 0; i < bits.length; i += 8) {
            let v = 0;
            for (let j = 0; j < 8; j++) v = (v << 1) | bits[i + j];
            dataBytes.push(v);
        }
        const padBytes = [0xec, 0x11];
        for (let p = 0; dataBytes.length < totalDataBytes; p++) {
            dataBytes.push(padBytes[p % 2]);
        }

        // Split into RS blocks and interleave
        const dataBlocks = [];
        const ecBlocks = [];
        let offset = 0;
        for (const [count, size] of blockGroups) {
            for (let i = 0; i < count; i++) {
                const block = dataBytes.slice(offset, offset + size);
                offset += size;
                dataBlocks.push(block);
                ecBlocks.push(rsRemainder(block, ecLen));
            }
        }

        const interleaved = [];
        const maxDataLen = Math.max(...dataBlocks.map(b => b.length));
        for (let i = 0; i < maxDataLen; i++) {
            for (const b of dataBlocks) if (i < b.length) interleaved.push(b[i]);
        }
        for (let i = 0; i < ecLen; i++) {
            for (const ec of ecBlocks) interleaved.push(ec[i]);
        }
        return { ver, codewords: interleaved };
    }

    function bchFormatBits(mask) {
        // Level L format indicator = 01, 5-bit data = (01 << 3) | mask
        const data = (0b01 << 3) | mask;
        let rem = data;
        for (let i = 0; i < 10; i++) rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        return ((data << 10) | rem) ^ 0x5412;
    }

    function golayVersionBits(ver) {
        let rem = ver;
        for (let i = 0; i < 12; i++) rem = (rem << 1) ^ ((rem >>> 11) * 0x1f25);
        return (ver << 12) | rem;
    }

    function buildMatrix(text) {
        const bytes = utf8Bytes(text);
        const { ver, codewords } = encodeData(bytes);
        const size = ver * 4 + 17;
        const modules = Array.from({ length: size }, () => new Uint8Array(size));
        const isFunction = Array.from({ length: size }, () => new Uint8Array(size));

        function setFunc(r, c, dark) {
            if (r >= 0 && r < size && c >= 0 && c < size) {
                modules[r][c] = dark ? 1 : 0;
                isFunction[r][c] = 1;
            }
        }

        // Finder patterns + separators
        function drawFinder(r0, c0) {
            for (let dr = -1; dr <= 7; dr++) {
                for (let dc = -1; dc <= 7; dc++) {
                    const r = r0 + dr, c = c0 + dc;
                    if (r < 0 || r >= size || c < 0 || c >= size) continue;
                    const inOuter = dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6;
                    const dark = inOuter && (
                        dr === 0 || dr === 6 || dc === 0 || dc === 6 ||
                        (dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4)
                    );
                    setFunc(r, c, dark);
                }
            }
        }
        drawFinder(0, 0);
        drawFinder(0, size - 7);
        drawFinder(size - 7, 0);

        // Alignment patterns
        const align = VERSIONS[ver][3];
        for (const r of align) {
            for (const c of align) {
                if ((r === 6 && c === 6) || (r === 6 && c === size - 7) || (r === size - 7 && c === 6)) continue;
                for (let dr = -2; dr <= 2; dr++) {
                    for (let dc = -2; dc <= 2; dc++) {
                        const dark = Math.max(Math.abs(dr), Math.abs(dc)) !== 1;
                        setFunc(r + dr, c + dc, dark);
                    }
                }
            }
        }

        // Timing patterns
        for (let i = 8; i < size - 8; i++) {
            setFunc(6, i, i % 2 === 0);
            setFunc(i, 6, i % 2 === 0);
        }

        // Reserve format info & dark module
        for (let i = 0; i <= 8; i++) {
            if (i !== 6) {
                setFunc(8, i, false);
                setFunc(i, 8, false);
            }
        }
        for (let i = size - 8; i < size; i++) {
            setFunc(8, i, false);
            setFunc(i, 8, false);
        }
        setFunc(size - 8, 8, true);

        // Version info (for V7+)
        if (ver >= 7) {
            const vbits = golayVersionBits(ver);
            for (let i = 0; i < 18; i++) {
                const bit = ((vbits >>> i) & 1) === 1;
                const a = Math.floor(i / 3);
                const b = size - 11 + (i % 3);
                setFunc(a, b, bit);
                setFunc(b, a, bit);
            }
        }

        // Place data codewords in zigzag pattern
        let bitIdx = 0;
        const totalBits = codewords.length * 8;
        let upward = true;
        for (let right = size - 1; right >= 1; right -= 2) {
            if (right === 6) right = 5;
            for (let vert = 0; vert < size; vert++) {
                const r = upward ? (size - 1 - vert) : vert;
                for (let j = 0; j < 2; j++) {
                    const c = right - j;
                    if (!isFunction[r][c]) {
                        let dark = 0;
                        if (bitIdx < totalBits) {
                            dark = (codewords[bitIdx >>> 3] >>> (7 - (bitIdx & 7))) & 1;
                            bitIdx++;
                        }
                        modules[r][c] = dark;
                    }
                }
            }
            upward = !upward;
        }

        // Try all 8 masks and pick the lowest penalty
        const maskFn = [
            (r, c) => (r + c) % 2 === 0,
            (r, c) => r % 2 === 0,
            (r, c) => c % 3 === 0,
            (r, c) => (r + c) % 3 === 0,
            (r, c) => (Math.floor(r / 2) + Math.floor(c / 3)) % 2 === 0,
            (r, c) => ((r * c) % 2 + (r * c) % 3) === 0,
            (r, c) => (((r * c) % 2 + (r * c) % 3) % 2) === 0,
            (r, c) => (((r + c) % 2 + (r * c) % 3) % 2) === 0
        ];

        function applyFormat(grid, mask) {
            const fmt = bchFormatBits(mask);
            for (let i = 0; i <= 5; i++) grid[8][i] = (fmt >>> i) & 1;
            grid[8][7] = (fmt >>> 6) & 1;
            grid[8][8] = (fmt >>> 7) & 1;
            grid[7][8] = (fmt >>> 8) & 1;
            for (let i = 9; i < 15; i++) grid[14 - i][8] = (fmt >>> i) & 1;
            for (let i = 0; i < 8; i++) grid[size - 1 - i][8] = (fmt >>> i) & 1;
            for (let i = 8; i < 15; i++) grid[8][size - 15 + i] = (fmt >>> i) & 1;
            grid[size - 8][8] = 1;
        }

        function penalty(grid) {
            let score = 0;
            for (let r = 0; r < size; r++) {
                let run = 1;
                for (let c = 1; c < size; c++) {
                    if (grid[r][c] === grid[r][c - 1]) {
                        run++;
                        if (run === 5) score += 3;
                        else if (run > 5) score += 1;
                    } else run = 1;
                }
            }
            for (let c = 0; c < size; c++) {
                let run = 1;
                for (let r = 1; r < size; r++) {
                    if (grid[r][c] === grid[r - 1][c]) {
                        run++;
                        if (run === 5) score += 3;
                        else if (run > 5) score += 1;
                    } else run = 1;
                }
            }
            let darkCount = 0;
            for (let r = 0; r < size; r++) {
                for (let c = 0; c < size; c++) {
                    if (grid[r][c]) darkCount++;
                    if (r < size - 1 && c < size - 1) {
                        const v = grid[r][c];
                        if (v === grid[r][c + 1] && v === grid[r + 1][c] && v === grid[r + 1][c + 1]) score += 3;
                    }
                }
            }
            score += Math.floor(Math.abs(darkCount * 20 - size * size * 10) / (size * size)) * 10;
            return score;
        }

        let bestGrid = null;
        let bestScore = Infinity;
        for (let m = 0; m < 8; m++) {
            const g = modules.map(row => new Uint8Array(row));
            const fn = maskFn[m];
            for (let r = 0; r < size; r++) {
                for (let c = 0; c < size; c++) {
                    if (!isFunction[r][c] && fn(r, c)) g[r][c] ^= 1;
                }
            }
            applyFormat(g, m);
            const s = penalty(g);
            if (s < bestScore) {
                bestScore = s;
                bestGrid = g;
            }
        }
        return bestGrid;
    }

    function QRCodeSVG(text, opts) {
        const options = opts || {};
        const quiet = options.quiet != null ? options.quiet : 4;
        const fg = options.fg || '#121036';
        const bg = options.bg || '#ffffff';
        const px = options.size || 240;
        const grid = buildMatrix(String(text || 'GIFTCARD-SHOP'));
        const n = grid.length;
        const total = n + quiet * 2;

        let path = '';
        for (let r = 0; r < n; r++) {
            for (let c = 0; c < n; c++) {
                if (grid[r][c]) {
                    path += `M${c + quiet},${r + quiet}h1v1h-1z`;
                }
            }
        }
        return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${total} ${total}" width="${px}" height="${px}" shape-rendering="crispEdges" role="img" aria-label="Payment QR Code">` +
            `<rect width="${total}" height="${total}" fill="${bg}" rx="1.5"/>` +
            `<path d="${path}" fill="${fg}"/>` +
            `</svg>`;
    }

    global.QRCodeSVG = QRCodeSVG;
})(window);

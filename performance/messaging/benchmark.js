(async () => {
    if (location.hostname !== 'localhost' || location.port !== '8091') {
        throw new Error('Execute somente no ambiente local de mensageria.');
    }

    const mode = prompt('Modo do experimento: sync ou async');

    if (!['sync', 'async'].includes(mode)) {
        throw new Error('Modo inválido.');
    }

    const current = await fetch('/api/session/current', {
        credentials: 'same-origin',
        headers: {
            'X-Session-Context': 'restore'
        }
    });

    if (!current.ok) {
        throw new Error(`Sessão indisponível: ${current.status}`);
    }

    const profile = await current.json();

    if (!profile.contextId) {
        throw new Error('Contexto da sessão indisponível.');
    }

    const samples = [];
    const batch = Date.now();
    const warmup = 3;
    const repetitions = 20;

    for (let i = 0; i < warmup + repetitions; i++) {
        const email = `benchmark-${mode}-${batch}-${i}@example.org`;
        const start = performance.now();

        const response = await fetch('/api/invitations', {
            method: 'POST',
            credentials: 'same-origin',
            headers: {
                'Content-Type': 'application/json',
                'X-Session-Context': profile.contextId
            },
            body: JSON.stringify({
                email,
                role: 'TEACHER'
            })
        });

        const elapsed = performance.now() - start;

        if (response.status !== 204) {
            throw new Error(`Requisição ${i} retornou HTTP ${response.status}`);
        }

        if (i >= warmup) {
            samples.push(elapsed);
        }

        await new Promise(resolve => setTimeout(resolve, 300));
    }

    const sorted = [...samples].sort((a, b) => a - b);

    const percentile = p =>
        sorted[Math.ceil(sorted.length * p) - 1];

    const mean = samples.reduce((sum, value) => sum + value, 0)
        / samples.length;

    const median = (
        sorted[sorted.length / 2 - 1] +
        sorted[sorted.length / 2]
    ) / 2;

    const result = {
        mode,
        batch,
        samples: samples.length,
        meanMs: Number(mean.toFixed(3)),
        medianMs: Number(median.toFixed(3)),
        p95Ms: Number(percentile(0.95).toFixed(3)),
        minMs: Number(sorted[0].toFixed(3)),
        maxMs: Number(sorted[sorted.length - 1].toFixed(3))
    };

    console.table([result]);
    console.log(JSON.stringify({result, samples}));

    return result;
})();
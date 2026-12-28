import { GUILLOCHE_HEIGHT, guilloche } from './guilloche';

describe('guilloche', () => {
  const hash = '926e10c458315ec9186767af99ce0a3edb010a349bc1c7f682c5bb2bc365d279';

  it('desenha sempre a mesma trama para o mesmo hash', () => {
    expect(guilloche(hash)).toEqual(guilloche(hash));
  });

  it('muda a trama quando o hash muda', () => {
    expect(guilloche(hash)).not.toEqual(guilloche('a' + hash.slice(1)));
  });

  it.each([hash, '0'.repeat(64), 'f'.repeat(64)])(
    'não ultrapassa a faixa com o hash %s',
    (value) => {
      const heights = guilloche(value).flatMap((line) => line.match(/ -?[\d.]+/g)!.map(Number));

      expect(Math.min(...heights)).toBeGreaterThanOrEqual(0);
      expect(Math.max(...heights)).toBeLessThanOrEqual(GUILLOCHE_HEIGHT);
    },
  );
});

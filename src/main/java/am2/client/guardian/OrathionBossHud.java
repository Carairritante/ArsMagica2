package am2.client.guardian;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Cálculos puros (sem OpenGL) para a HUD evoluída do Orathion:
 * paleta por fase, urgência da janela de contra-ataque, radar direcional
 * de ameaças/oportunidades fora do campo de visão e aviso de mana baixa.
 */
final class OrathionBossHud {
	static final int MAX_INDICATORS = 4;
	static final double MAX_RADAR_RANGE = 95D;
	static final double THREAT_CONE_RAD = Math.toRadians(42D);
	static final double OPPORTUNITY_CONE_RAD = Math.toRadians(38D);
	static final float LOW_MANA_THRESHOLD = 0.25F;

	private OrathionBossHud() {}

	/** Paleta e estilo da barra de vida conforme fase, estado vulnerável e crise final. */
	static final class BarPalette {
		final double leftR, leftG, leftB;
		final double rightR, rightG, rightB;
		final double trimR, trimG, trimB;
		final int titleColor;

		BarPalette(double leftR, double leftG, double leftB,
				double rightR, double rightG, double rightB,
				double trimR, double trimG, double trimB, int titleColor) {
			this.leftR = leftR;
			this.leftG = leftG;
			this.leftB = leftB;
			this.rightR = rightR;
			this.rightG = rightG;
			this.rightB = rightB;
			this.trimR = trimR;
			this.trimG = trimG;
			this.trimB = trimB;
			this.titleColor = titleColor;
		}
	}

	static BarPalette barPalette(int phase, boolean spent, double beat, boolean crisis, double shimmer) {
		double lr, lg, lb, rr, rg, rb, tr, tg, tb;
		int title;
		if (phase <= 1) {
			lr = 0.46; lg = 0.17; lb = 0.86;
			rr = 0.96; rg = 0.72; rb = 0.28;
			tr = 0.88; tg = 0.68; tb = 0.98;
			title = 0xE6C6FF;
		} else if (phase == 2) {
			lr = 0.92; lg = 0.54; lb = 0.14;
			rr = 1.00; rg = 0.88; rb = 0.42;
			tr = 1.00; tg = 0.82; tb = 0.34;
			title = 0xFFD76A;
		} else {
			lr = 0.24; lg = 0.74; lb = 0.98;
			rr = 0.84; rg = 0.70; rb = 1.00;
			tr = 0.50; tg = 0.90; tb = 1.00;
			title = 0x9BEBFF;
		}
		if (spent) {
			double k = 0.35 + 0.45 * clamp01(beat);
			lr = lerp(lr, 1.00, k);
			lg = lerp(lg, 0.84, k);
			lb = lerp(lb, 0.38, k);
			rr = lerp(rr, 1.00, k);
			rg = lerp(rg, 0.96, k);
			rb = lerp(rb, 0.72, k);
			tr = lerp(tr, 1.00, k);
			tg = lerp(tg, 0.90, k);
			tb = lerp(tb, 0.50, k);
		} else if (crisis) {
			double k = 0.25 * clamp01(shimmer);
			lr = lerp(lr, 1.00, k);
			lg = lerp(lg, 0.92, k);
			lb = lerp(lb, 1.00, k);
			tr = lerp(tr, 1.00, k);
			tg = lerp(tg, 0.45, k);
			tb = lerp(tb, 0.65, k);
		}
		return new BarPalette(lr, lg, lb, rr, rg, rb, tr, tg, tb, title);
	}

	/** Tipo visual de indicador no radar direcional fora da tela. */
	enum MarkerRole {
		COUNTER(4, OPPORTUNITY_CONE_RAD, 1.00F, 0.84F, 0.30F, true),
		CRITICAL(3, THREAT_CONE_RAD, 1.00F, 0.24F, 0.16F, false),
		STRIKE(2, THREAT_CONE_RAD, 1.00F, 0.54F, 0.16F, false),
		LAW_RUNE(1, OPPORTUNITY_CONE_RAD, 0.72F, 0.42F, 1.00F, true);

		final int priority;
		final double minAngleRad;
		final float r, g, b;
		final boolean opportunity;

		MarkerRole(int priority, double minAngleRad, float r, float g, float b, boolean opportunity) {
			this.priority = priority;
			this.minAngleRad = minAngleRad;
			this.r = r;
			this.g = g;
			this.b = b;
			this.opportunity = opportunity;
		}
	}

	static final class Target {
		final double x, z;
		final MarkerRole role;

		Target(double x, double z, MarkerRole role) {
			this.x = x;
			this.z = z;
			this.role = role;
		}
	}

	static final class Indicator {
		final MarkerRole role;
		final double relAngleRad;
		final double dirX, dirY;
		final double screenX, screenY;
		final double urgency;
		final double distance;

		Indicator(MarkerRole role, double relAngleRad, double dirX, double dirY,
				double screenX, double screenY, double urgency, double distance) {
			this.role = role;
			this.relAngleRad = relAngleRad;
			this.dirX = dirX;
			this.dirY = dirY;
			this.screenX = screenX;
			this.screenY = screenY;
			this.urgency = urgency;
			this.distance = distance;
		}
	}

	/**
	 * Calcula o ângulo horizontal relativo (em radianos, {@code -PI..PI}) do jogador até {@code (tx, tz)}.
	 * Convenção do Minecraft: {@code yaw = 0 -> +Z (Sul)}, {@code 90 -> -X (Oeste)}, {@code 180 -> -Z (Norte)}.
	 * Retorna {@code 0} à frente, {@code +PI/2} à direita, {@code -PI/2} à esquerda, {@code +-PI} atrás.
	 */
	static double relativeBearing(double playerX, double playerZ, float playerYawDeg, double targetX, double targetZ) {
		double dx = targetX - playerX;
		double dz = targetZ - playerZ;
		double yaw = Math.toRadians(playerYawDeg);
		double fwdX = -Math.sin(yaw);
		double fwdZ = Math.cos(yaw);
		double rightX = -Math.cos(yaw);
		double rightZ = -Math.sin(yaw);
		double fwdDot = dx * fwdX + dz * fwdZ;
		double rightDot = dx * rightX + dz * rightZ;
		return Math.atan2(rightDot, fwdDot);
	}

	/** Filtra, ordena por prioridade/distância e projeta até {@value #MAX_INDICATORS} indicadores fora da visão. */
	static List<Indicator> computeIndicators(double playerX, double playerZ, float playerYawDeg,
			double screenW, double screenH, List<Target> targets) {
		if (targets == null || targets.isEmpty() || screenW <= 0 || screenH <= 0) {
			return Collections.emptyList();
		}
		List<Indicator> out = new ArrayList<Indicator>();
		double cx = screenW * 0.5D;
		double cy = screenH * 0.5D;
		double rx = Math.max(48D, Math.min(screenW * 0.36D, screenW * 0.5D - 28D));
		double ry = Math.max(36D, Math.min(screenH * 0.32D, screenH * 0.5D - 40D));

		for (Target t : targets) {
			if (t == null || t.role == null) continue;
			double dist = Math.hypot(t.x - playerX, t.z - playerZ);
			if (dist < 2.0D || dist > MAX_RADAR_RANGE) continue;
			double rel = relativeBearing(playerX, playerZ, playerYawDeg, t.x, t.z);
			if (Math.abs(rel) < t.role.minAngleRad) continue;
			double dirX = Math.sin(rel);
			double dirY = -Math.cos(rel);
			double sx = cx + dirX * rx;
			double sy = cy + dirY * ry;
			double proximity = 1.0D - clamp01((dist - 10D) / (MAX_RADAR_RANGE - 10D));
			double urgency = t.role == MarkerRole.CRITICAL || t.role == MarkerRole.COUNTER
					? 0.55D + 0.45D * proximity
					: 0.35D + 0.65D * proximity;
			out.add(new Indicator(t.role, rel, dirX, dirY, sx, sy, urgency, dist));
		}

		Collections.sort(out, new Comparator<Indicator>() {
			@Override
			public int compare(Indicator a, Indicator b) {
				int p = Integer.compare(b.role.priority, a.role.priority);
				if (p != 0) return p;
				return Double.compare(a.distance, b.distance);
			}
		});
		if (out.size() > MAX_INDICATORS) {
			return new ArrayList<Indicator>(out.subList(0, MAX_INDICATORS));
		}
		return out;
	}

	/** Intensidade (0..1) do alerta de mana baixa quando o jogador luta com Mana Shield ligado. */
	static double lowManaAlertStrength(boolean hasManaShield, float currentMana, float maxMana) {
		if (!hasManaShield || maxMana <= 0F) return 0D;
		float ratio = Math.max(0F, Math.min(1F, currentMana / maxMana));
		if (ratio >= LOW_MANA_THRESHOLD) return 0D;
		return clamp01((LOW_MANA_THRESHOLD - ratio) / LOW_MANA_THRESHOLD);
	}

	/** Verdadeiro nos últimos 1,2s (24 ticks) da janela de contra-ataque. */
	static boolean isCounterUrgent(int ticksLeft) {
		return ticksLeft > 0 && ticksLeft <= 24;
	}

	private static double clamp01(double v) {
		return v < 0D ? 0D : v > 1D ? 1D : v;
	}

	private static double lerp(double a, double b, double k) {
		return a + (b - a) * k;
	}
}

package PacoteRoboTeste;
import robocode.*;

//import java.awt.Color;

// API help : https://robocode.sourceforge.io/docs/robocode/robocode/Robot.html

/**ddasss
 * RoboTeste - a robot by (your name here)
 */
public class RoboTeste extends AdvancedRobot
{
	private int ngmNaMira = 0;
	private enum Estado { PROCURAR, ATACAR }
    private Estado estado = Estado.PROCURAR;
	private int direcao = 1;
	/**
	 * run: RoboTeste's default behavior
	 */
	public void run() {
			// Canhão, radar e corpo giram de forma independente
			setAdjustGunForRobotTurn(true);
			setAdjustRadarForGunTurn(true);
			setAdjustRadarForRobotTurn(true);
			setColors(Color.red, Color.blue, Color.green);

			while (true) {
				ngmNaMira++;
				if (ngmNaMira > 10) {
					estado = Estado.PROCURAR;
				}

				switch (estado) {
					case PROCURAR:
						// Varre o mapa com o radar e anda em curva
						setTurnRadarRight(360);
						setTurnRight(30);
						setAhead(100 * direcao);
						break;

					case ATACAR:
						// Radar, canhão e movimento são tratados em onScannedRobot
						if (getDistanceRemaining() == 0) {
							direcao *= -1;
							setAhead(150 * direcao);
						}
						break;
				}
				execute();
			}
		}

	/**
	 * onScannedRobot: What to do when you see another robot
	 */
	public void onScannedRobot(ScannedRobotEvent e) {
		// Replace the next line with any behavior you would like
		double angulo = getHeading() + e.getBearing() - getGunHeading();
        turnGunRight(angulo);
		fire(2);
		turnGunRight(180);
	}

	/**
	 * onHitByBullet: What to do when you're hit by a bullet
	 */
	public void onHitByBullet(HitByBulletEvent e) {
		// Replace the next line with any behavior you would like
		back(10);
	}
	
	/**
	 * onHitWall: What to do when you hit a wall
	 */
	public void onHitWall(HitWallEvent e) {
		// Replace the next line with any behavior you would like
		back(20);
	}	
}

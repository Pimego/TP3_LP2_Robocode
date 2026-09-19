package PacoteRoboTeste;

import robocode.*;
import java.awt.Color;

interface Estrategia {
    void executar(RoboTeste robo);
}

public class RoboTeste extends AdvancedRobot {

    private int ngmNaMira = 0;
    private Estrategia estrategia;
    private int direcao = 1;
    private LidarAlisson lidarAlisson;

    public void run() {

        setAdjustGunForRobotTurn(true);
        setAdjustRadarForGunTurn(true);
        setAdjustRadarForRobotTurn(true);
        setColors(Color.red, Color.blue, Color.green);

        lidarAlisson = new LidarAlisson(this);

        estrategia = new Procurar();

        while (true) {
            ngmNaMira++;
            if (ngmNaMira > 10 && !(estrategia instanceof LidarAlisson)) {
                estrategia = new Procurar();
            }

            estrategia.executar(this);
        }
    }

    // quando acha um robo
    public void onScannedRobot(ScannedRobotEvent e) {
        String nomeRobo = e.getName();
        System.out.println(nomeRobo);
        if (nomeRobo.equals("Crazy")) {
            stop();
            estrategia = lidarAlisson;
        } else {
            ngmNaMira = 0;
            estrategia = new Atacar();

            double angulo = getHeading() + e.getBearing() - getGunHeading();

            turnGunRight(angulo);
            fire(2);
            turnGunRight(180);
        }

    }

    // quanodo atiram nele
    public void onHitByBullet(HitByBulletEvent e) {
        back(10);
    }

    // quando bate na parede
    public void onHitWall(HitWallEvent e) {
        back(20);
    }

    public int getDirecao() {
        return direcao;
    }

    public void inverterDirecao() {
        direcao *= -1;
    }
}


class Procurar implements Estrategia {
    @Override
    public void executar(RoboTeste robo) {
        // Varre o mapa com o radar e anda em curva
        robo.setTurnRadarRight(360);

        robo.setTurnRight(30);
        robo.setAhead(100 * robo.getDirecao());

        robo.execute();
    }
}

class Atacar implements Estrategia {
    @Override
    public void executar(RoboTeste robo) {

        if (robo.getDistanceRemaining() == 0) {
            robo.inverterDirecao();
            robo.setAhead(150 * robo.getDirecao());
        }
        robo.execute();
    }
}

class LidarAlisson implements Estrategia {
    double altura, largura;
    Boolean chegouborda = false;
    int bordaAtual;

    public LidarAlisson(RoboTeste robo) {
        altura = robo.getBattleFieldHeight();
        largura = robo.getBattleFieldWidth();
    }

    private void irAteBorda(RoboTeste robo) {
        double distanciaCima = altura - robo.getY();
        double distanciaBaixo = robo.getY();
        double distanciaDireita = largura - robo.getX();
        double distanciaEsquerda = robo.getX();

        double menor = Math.min(
                Math.min(distanciaCima, distanciaBaixo),
                Math.min(distanciaDireita, distanciaEsquerda));

        if (menor == distanciaCima) {
            bordaAtual = 0;
            robo.setTurnRight(0 - robo.getHeading());
        }

        if (menor == distanciaDireita) {
            bordaAtual = 1;
            robo.setTurnRight(90 - robo.getHeading());
        }

        if (menor == distanciaBaixo) {
            bordaAtual = 2;
            robo.setTurnRight(180 - robo.getHeading());
        }

        if (menor == distanciaEsquerda) {
            bordaAtual = 3;
            robo.setTurnRight(270 - robo.getHeading());
        }

        robo.setAhead(menor);
        robo.execute();

        if (robo.getX() <= 50 || robo.getX() >= largura - 50 || robo.getY() <= 50 || robo.getY() >= altura - 50) {
            chegouborda = true;
        }
    }

    private void darVolta(RoboTeste robo) {

        double posx = robo.getX();
        double posy = robo.getY();

        if (bordaAtual == 0) {
            robo.setTurnRight(90 - robo.getHeading());
            robo.setAhead(largura - posx);
            bordaAtual = 1;

        } else if (bordaAtual == 1) {
            robo.setTurnRight(180 - robo.getHeading());
            robo.setAhead(posy);
            bordaAtual = 2;

        } else if (bordaAtual == 2) {
            robo.setTurnRight(270 - robo.getHeading());
            robo.setAhead(posx);
            bordaAtual = 3;

        } else if (bordaAtual == 3) {
            robo.setTurnRight(360 - robo.getHeading());
            robo.setAhead(altura - posy);
            bordaAtual = 0;
        }
        
        robo.execute();
    }

    @Override
    public void executar(RoboTeste robo) {
        if (!chegouborda) {
            irAteBorda(robo);
        } else {
            darVolta(robo);
        }

    }

}

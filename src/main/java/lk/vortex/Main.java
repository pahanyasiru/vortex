package lk.vortex;

import lk.vortex.util.HibernateUtil;
import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.loader.WebappLoader;
import org.apache.catalina.startup.Tomcat;

import java.io.File;

public class Main {

    private static final int SERVER_PORT = 8080;

    public static void main(String[] args) {

        HibernateUtil.getSessionFactory();
        try {

            Tomcat tomcat = new Tomcat();
            tomcat.setPort(SERVER_PORT);
            tomcat.getConnector();

            File webAppDir = new File("src/main/webapp");
            Context context = tomcat.addWebapp("/vortex", webAppDir.getAbsolutePath());
            context.setParentClassLoader(Main.class.getClassLoader());

            WebappLoader loader = new WebappLoader();
            loader.setDelegate(true);
            context.setLoader(loader);

            tomcat.start();
            System.out.println("VORTEX Server started at http://localhost:" + SERVER_PORT + "/vortex");
            tomcat.getServer().await();

        } catch (LifecycleException e) {
            throw new RuntimeException(e);
        }
    }
}

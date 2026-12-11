/* (c) https://github.com/MontiCore/monticore */

package umlp;

import de.monticore.io.paths.GlobExpressionEvaluator;
import de.monticore.io.paths.MCPath;
import de.se_rwth.commons.logging.Log;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

public class MCPathUtil {

  public static List<URL> getAllModels(MCPath path, String pathRegex){
    List<URL> res = new ArrayList<>();

    for (Path entry : path.getEntries()) {
      if(entry.toString().endsWith(".jar") || entry.toString().endsWith(".zip")){
        GlobExpressionEvaluator inJar = new GlobExpressionEvaluator(pathRegex, MCPath.getJarFS(entry.toFile()), true);
        res.addAll(toUrls(inJar.evaluate(new File("/"))));
      }else{
        File file = entry.toFile();
        if(file.exists()){
          GlobExpressionEvaluator outOfJar = new GlobExpressionEvaluator(pathRegex, FileSystems.getDefault(), false);
          res.addAll(toUrls(outOfJar.evaluate(file)));
        }
      }
    }

    return res;
  }

  /**
   * Opens a model (or other resource) of the model path, e.g., a jar: URL of {@link #getAllModels},
   * without the JVM-wide jar cache. The tool runs in the Gradle daemon, whose JVM outlives the build: a cached
   * jar keeps the table of contents of the jar from when it was first opened, so after the jar is rewritten
   * (e.g., the models jar of a module after a model change), reading from it fails
   * ("EOFException: Unexpected end of ZLIB input stream") or returns old content.
   * Closing the stream of a cached connection does not close the jar, an uncached one does.
   */
  public static InputStream openUncached(URL resource) throws IOException {
    URLConnection connection = resource.openConnection();
    connection.setUseCaches(false);
    return connection.getInputStream();
  }

  protected static List<URL> toUrls(Collection<URI> uris){
    return uris.stream().map(uri -> {
      try {
        return uri.toURL();
      } catch (MalformedURLException e) {
        Log.error("Can not turn uri into url " + uri);
        return null;
      }
    }).collect(Collectors.toList());
  }

}

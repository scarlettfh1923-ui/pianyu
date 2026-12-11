import com.sun.source.util.JavacTask;
import javax.tools.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public class ParseSources {
 public static void main(String[] args)throws Exception {
  JavaCompiler c=ToolProvider.getSystemJavaCompiler();DiagnosticCollector<JavaFileObject> diagnostics=new DiagnosticCollector<>();try(StandardJavaFileManager fm=c.getStandardFileManager(diagnostics,null,null)){
   List<File> files;try(var s=Files.walk(Path.of(args[0]))){files=s.filter(p->p.toString().endsWith(".java")).map(Path::toFile).toList();}
   JavacTask t=(JavacTask)c.getTask(null,fm,diagnostics,List.of("-proc:none","--release","17"),null,fm.getJavaFileObjectsFromFiles(files));t.parse();boolean failed=false;for(var d:diagnostics.getDiagnostics()){System.out.println(d);if(d.getKind()==Diagnostic.Kind.ERROR)failed=true;}if(failed)throw new AssertionError("Parse failed");System.out.println("PASS Java syntax: "+files.size()+" Android source files (not Android type checking)");
  }
 }
}

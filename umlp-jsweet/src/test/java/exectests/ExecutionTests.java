package exectests;

import org.junit.jupiter.api.Test;
import resources.exectests.AnonymousInnerClassRuntimeCheck;
import resources.exectests.ArrayStreamAdapterRuntimeCheck;
import resources.exectests.CollectionsSingletonRuntimeCheck;
import resources.exectests.DateArithmeticAsyncArgumentRuntimeCheck;
import resources.exectests.EnumRuntimeCheck;
import resources.exectests.EnumRuntimeCheckColor;
import resources.exectests.FunctionDisplayGraphRuntimeCheck;
import resources.exectests.FutureAdapterRuntimeCheck;
import resources.exectests.JsonArrayMemberRuntimeCheck;
import resources.exectests.JsonIdListRuntimeCheck;
import resources.exectests.LocalDateRuntimeCheck;
import resources.exectests.MapRuntimeCheck;
import resources.exectests.NestedFlatMapElement;
import resources.exectests.NestedFlatMapElementSource;
import resources.exectests.NestedFlatMapRuntimeCheck;
import resources.exectests.OptionalAdapterRuntimeCheck;
import resources.exectests.OptionalRuntimeCheckAnimal;
import resources.exectests.OptionalRuntimeCheckDog;
import resources.exectests.StaticCollectionConstructorRuntimeCheck;
import resources.exectests.StringSplitRuntimeCheck;
import resources.exectests.UtilArraysRuntimeCheck;
import util.ExecTestRunner;

public class ExecutionTests {

  @Test
  public void testAnonymousInnerClasses()  {
    ExecTestRunner.runExecutionTest(AnonymousInnerClassRuntimeCheck.class);
  }

  @Test
  public void testArrayStream() {
    ExecTestRunner.runExecutionTest(ArrayStreamAdapterRuntimeCheck.class);
  }

  @Test
  public void testOptional() {
    ExecTestRunner.runExecutionTest(OptionalAdapterRuntimeCheck.class, OptionalRuntimeCheckAnimal.class,
        OptionalRuntimeCheckDog.class);
  }

  @Test
  public void testEnum() {
    ExecTestRunner.runExecutionTest(EnumRuntimeCheck.class, EnumRuntimeCheckColor.class);
  }

  @Test
  public void testCollection() {
    ExecTestRunner.runExecutionTest(CollectionsSingletonRuntimeCheck.class);
  }

  @Test
  public void testFuture() {
    ExecTestRunner.runExecutionTest(FutureAdapterRuntimeCheck.class);
  }

  @Test
  public void testUtilArrays() {
    ExecTestRunner.runExecutionTest(UtilArraysRuntimeCheck.class);
  }

  /** JsonObject#getArrayMember and #getArrayMemberOpt become AsyncLists over the elements of the JSON array */
  @Test
  public void testJsonArrayMember() {
    ExecTestRunner.runExecutionTest(JsonArrayMemberRuntimeCheck.class);
  }

  @Test
  public void testJsonIdList() {
    ExecTestRunner.runExecutionTest(JsonIdListRuntimeCheck.class);
  }

  @Test
  public void testStringSplit() {
    ExecTestRunner.runExecutionTest(StringSplitRuntimeCheck.class);
  }

  @Test
  public void testLocalDate() {
    ExecTestRunner.runExecutionTest(LocalDateRuntimeCheck.class);
  }

  @Test
  public void testDateArithmeticWithAsyncArgument() {
    ExecTestRunner.runExecutionTest(DateArithmeticAsyncArgumentRuntimeCheck.class);
  }

  @Test
  public void testMap() {
    ExecTestRunner.runExecutionTest(MapRuntimeCheck.class);
  }

  /** a method whose only async call is the constructor of a JDK collection becomes async */
  @Test
  public void testStaticCollectionConstructor() {
    ExecTestRunner.runExecutionTest(StaticCollectionConstructorRuntimeCheck.class);
  }

  @Test
  public void testNestedFlatMap() {
    ExecTestRunner.runExecutionTest(NestedFlatMapRuntimeCheck.class,
        NestedFlatMapElement.class, NestedFlatMapElementSource.class);
  }

  @Test
  public void testFunctionDisplayGraph() {
    ExecTestRunner.runExecutionTest(FunctionDisplayGraphRuntimeCheck.class);
  }
}
